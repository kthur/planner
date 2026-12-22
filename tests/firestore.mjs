// java -Duser.language=en -Duser.country=US -jar emulator.jar --host 127.0.0.1 --port 18790 --project_id demo-planner --rules firestore.rules
// node tests/firestore.mjs (Node 18+)
const base = 'projects/demo-planner/databases/(default)/documents'
const url = 'http://127.0.0.1:18790/v1/' + base
const id = 'GP-' + Date.now()
const group = 'groups/' + id
const path = group + '/entries/e'
const s = stringValue => ({stringValue})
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
await check('b',[membership('removeAllFromArray','b'),update('users/b',{},'groupId')],200)
await check('b',path,403)
await check('a',[{delete:base+'/'+path}],200)
