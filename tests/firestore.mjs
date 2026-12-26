// java -Duser.language=en -Duser.country=US -jar emulator.jar --host 127.0.0.1 --port 18790 --project_id demo-planner --rules firestore.rules
// node tests/firestore.mjs (Node 18+)
const base = 'projects/demo-planner/databases/(default)/documents'
const url = 'http://127.0.0.1:18790/v1/' + base
const id = 'GP-' + Date.now()
const group = 'groups/' + id
const path = group + '/entries/e'
const goalPath = group + '/goals/g1'
const s = stringValue => ({stringValue})
const n = integerValue => ({integerValue: String(integerValue)})
const d = doubleValue => ({doubleValue})
const list = (...uids) => ({arrayValue:{values:uids.map(s)}})
const update = (p, fields, ...mask) => ({update:{name:base+'/'+p,fields}, ...(mask.length?{updateMask:{fieldPaths:mask}}:{})})
const profile = uid => update('users/'+uid,{groupId:s(id)})
const membership = (action, uid) => ({
  transform: {document: base+'/'+group, fieldTransforms: [{fieldPath:'members',[action]:list(uid).arrayValue}]}
})
const members = (...ids) => update(group,{members:list(...ids)},'members')
async function check(uid, operation, status) {
  const token = [{alg:'none',typ:'JWT'},{sub:uid,user_id:uid,aud:'demo-planner',iat:Math.floor(Date.now()/1000),exp:Math.floor(Date.now()/1000)+3600,iss:'https://securetoken.google.com/demo-planner',firebase:{sign_in_provider:'custom'}}].map(v=>Buffer.from(JSON.stringify(v)).toString('base64url')).join('.')+'.'
  const get = typeof operation === 'string'
  const res = await fetch(url+(get?'/'+operation:':commit'),{method:get?'GET':'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:get?undefined:JSON.stringify({writes:operation})})
  if(res.status !== status) throw Error(JSON.stringify(operation)+' '+await res.text())
  console.log(uid,status,get?operation:operation[0].update?.name || 'delete')
}

// Existing membership + entry contract checks
await check('a',[update(group,{groupId:s(id),createdBy:s('a'),members:list('a')}),profile('a')],200)
await check('b',group,403)
await check('b',[members('a','b','c'),profile('b')],403)
await check('b',[membership('appendMissingElements','b'),profile('b')],200)
await check('b',group,200)
await check('b',[update(group,{createdBy:s('b')},'createdBy')],403)
const entry = update(path,{userId:s('a'),id:s('e'),note:s('hello'),reactions:{mapValue:{fields:{}}}})
await check('b',[entry],403)
await check('a',[entry],200)
const reaction = uid => update(path,{reactions:{mapValue:{fields:{[uid]:s(uid==='b'?'👍':'😃')}}}},'reactions.'+uid)
await check('b',[reaction('b')],200)
await check('b',[reaction('a')],403)
await check('b',[update(path,{note:s('no')},'note')],403)
await check('a',[update(path,{note:s('changed')},'note')],200)
await check('a',[update(path,{userId:s('b')},'userId')],403)

// Expanded entry allowlist (v15) checks
await check('a',[update(path,{
  locationName: s('강남역'),
  entryType: s('DURATION'),
  count: n(0),
  durationSeconds: n(45),
  updatedAt: n(1735200000000),
  goalProgressSnapshot: { mapValue: { fields: {
    goalId: n(1),
    title: s('매일 운동'),
    category: s('exercise'),
    periodType: s('DAILY'),
    targetType: s('DURATION'),
    targetMinutes: n(30),
    targetCount: n(0),
    currentMinutes: n(15),
    currentCount: n(0),
    progressRatio: d(0.5),
    status: s('ACTIVE')
  }}}
}, 'locationName','entryType','count','durationSeconds','updatedAt','goalProgressSnapshot')],200)
await check('a',[update(path,{entryType:s('INVALID')},'entryType')],403)
await check('a',[update(path,{extraField:s('nope')},'extraField')],403)
// Toggle off reaction with empty string
await check('b',[update(path,{reactions:{mapValue:{fields:{b:s('')}}}},'reactions.b')],200)

// Group goals checks
const goalDoc = update(goalPath,{
  id: s('g1'),
  userId: s('b'),
  userName: s('Bob'),
  title: s('주 3시간 공부'),
  category: s('study'),
  periodType: s('WEEKLY'),
  periodKey: s('2026-W52'),
  startDate: n(1000),
  endDate: n(2000),
  targetType: s('DURATION'),
  targetMinutes: n(180),
  targetCount: n(0),
  currentMinutes: n(60),
  currentCount: n(0),
  progressRatio: d(0.33),
  status: s('ACTIVE'),
  createdAt: n(1000),
  updatedAt: n(1500)
})
await check('a',[update(goalPath,{id:s('g1'),userId:s('b')})],403) // cannot spoof userId
await check('b',[goalDoc],200)
await check('a',goalPath,200) // member read allowed
await check('c',goalPath,403) // non-member denied read
await check('c',[update(group+'/goals/g_bad',{id:s('g_bad'),userId:s('c'),startDate:n(10),endDate:n(20)})],403) // non-member denied write
await check('b',[update(group+'/goals/g_bad',{id:s('g_bad'),userId:s('b'),startDate:n(2000),endDate:n(1000)})],403) // endDate < startDate rejected
await check('a',[update(path,{createdAt:n(999)},'createdAt')],403) // createdAt immutable
await check('b',[update(goalPath,{currentMinutes:n(120),progressRatio:d(0.66),updatedAt:n(1600)},'currentMinutes','progressRatio','updatedAt')],200)
await check('b',[update(goalPath,{periodKey:s('2027-W01')},'periodKey')],403) // immutable field
await check('a',[update(goalPath,{status:s('COMPLETED')},'status')],200) // group creator allowed

// Non-creator member 'c' permissions check
await check('c',[membership('appendMissingElements','c'),profile('c')],200)
await check('c',goalPath,200)
await check('c',[update(goalPath,{status:s('ARCHIVED')},'status')],403)
await check('c',[{delete:base+'/'+goalPath}],403)
await check('c',[{delete:base+'/'+path}],403)
await check('c',[membership('removeAllFromArray','c'),update('users/c',{},'groupId')],200)

await check('b',[{delete:base+'/'+goalPath}],200)

// FCM tokens private per user
const tokPath = 'users/a/fcmTokens/t1'
await check('a',[update(tokPath,{token:s('fcm_abc'),updatedAt:n(123)})],200)
await check('b',[update(tokPath,{token:s('evil'),updatedAt:n(123)})],403)
await check('b',tokPath,403)
await check('c',tokPath,403)
await check('a',[update(tokPath,{token:s('fcm_abc'),extra:s('no')})],403)

// Member leave and cleanup
await check('b',[membership('removeAllFromArray','b'),update('users/b',{},'groupId')],200)
await check('b',path,403)
await check('a',[{delete:base+'/'+path}],200)
