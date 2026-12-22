// Run with Node 22.13+ from the repository root. Synthetic, in-memory data only.
import { DatabaseSync } from 'node:sqlite'
import { readFileSync } from 'node:fs'
import { deepStrictEqual } from 'node:assert'
const db = new DatabaseSync(':memory:')
const source = name => readFileSync('app/src/main/java/com/planner/tracker/data/'+name+'.kt','utf8')
const migration = source('AppDatabase').match(/CREATE INDEX IF NOT EXISTS index_entries_date ON entries\(date\)/)[0]
const sql = source('EntryDao').match(/SELECT category, SUM\(minutes\).*?GROUP BY category/)[0]
db.exec(`CREATE TABLE entries(id INTEGER PRIMARY KEY, date INTEGER, category TEXT, minutes INTEGER, count INTEGER);
WITH RECURSIVE rows(i) AS (SELECT 1 UNION ALL SELECT i+1 FROM rows WHERE i<100000)
INSERT INTO entries SELECT i, (i-1)/20, 'c'||(i%6), i%60, i%3 FROM rows;`)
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
db.close()
