// Run with Node 22.13+ from the repository root. Synthetic, in-memory data only.
import { DatabaseSync } from 'node:sqlite'
import { readFileSync } from 'node:fs'
import { deepStrictEqual, ok } from 'node:assert'
const db = new DatabaseSync(':memory:')
const source = name => readFileSync('app/src/main/java/com/planner/tracker/data/'+name+'.kt','utf8')
const migration = source('AppDatabase').match(/CREATE INDEX IF NOT EXISTS index_entries_date ON entries\(date\)/)[0]
const entryDao = source('EntryDao')
const sql = entryDao.match(/SELECT category, SUM\(minutes\).*?GROUP BY category/)[0]
const durationSql = entryDao.match(/SELECT category,\s+SUM\(CASE WHEN durationSeconds > 0[\s\S]*?GROUP BY category/)[0]
const spilloverSql = entryDao.match(/SELECT \* FROM entries\s+WHERE \(date >= :dayStart[\s\S]*?id ASC/)[0]
db.exec(`CREATE TABLE entries(id INTEGER PRIMARY KEY, date INTEGER, category TEXT, minutes INTEGER, durationSeconds INTEGER, count INTEGER, startTime INTEGER, endTime INTEGER);
WITH RECURSIVE rows(i) AS (SELECT 1 UNION ALL SELECT i+1 FROM rows WHERE i<100000)
INSERT INTO entries SELECT i, (i-1)/20, 'c'||(i%6), i%60, (i%60)*60, i%3, 0, 0 FROM rows;`)
function measure() {
  const args = [{start:2700,end:2730}]
  const query = db.prepare(sql)
  const result = query.all(...args)
  const plan = db.prepare('EXPLAIN QUERY PLAN '+sql).all(...args)[0].detail
  const samples = []
  for(let i=0;i<35;i++){
    const start = performance.now()
    query.all(...args)
    samples.push(performance.now()-start)
  }
  console.log(plan, 'median ms', samples.sort((a,b)=>a-b)[17].toFixed(3))
  return result
}
const before = measure()
db.exec(migration)
deepStrictEqual(measure(),before)
const durationPlan = db.prepare('EXPLAIN QUERY PLAN '+durationSql).all({start:2700,end:2730})
ok(durationPlan.some(r => String(r.detail).includes('index_entries_date')), 'Expected index_entries_date in getDurationStatsInRange plan')
console.log('durationStats plan:', durationPlan[0].detail)
const spilloverRows = db.prepare(spilloverSql).all({dayStart:2700,dayEnd:2730})
ok(spilloverRows.length > 0, 'Expected rows from getEntriesWithSpillover')
db.close()
