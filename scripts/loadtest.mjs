// Usage: node loadtest.mjs https://your-app.example [clients] [seconds]
// Every client must receive every ball, within 1 s of the first client that got it.
import WebSocket from 'ws'

const [base = 'http://localhost:8080', clients = '50', seconds = '30'] = process.argv.slice(2)
const url = base.replace(/^http/, 'ws') + '/ws?matchId=demo'
const arrivals = Array.from({ length: Number(clients) }, () => new Map())
let dropped = 0
let stopping = false

const sockets = arrivals.map((seen) => {
  const ws = new WebSocket(url)
  ws.on('message', (data) => {
    const msg = JSON.parse(data)
    if (msg.type === 'ball') seen.set(msg.seq, Date.now())
  })
  ws.on('close', () => { if (!stopping) dropped++ })
  ws.on('error', (e) => console.error(e.message))
  return ws
})

setTimeout(() => {
  stopping = true
  sockets.forEach((s) => s.close())
  // Only judge balls sent after everyone had joined and before we stopped.
  const firstFull = Math.max(...arrivals.map((m) => Math.min(...m.keys())))
  const lastFull = Math.min(...arrivals.map((m) => Math.max(...m.keys())))
  let balls = 0, missing = 0, worst = 0
  for (let seq = firstFull; seq <= lastFull; seq++) {
    balls++
    const times = arrivals.map((m) => m.get(seq)).filter(Boolean)
    missing += arrivals.length - times.length
    worst = Math.max(worst, Math.max(...times) - Math.min(...times))
  }
  const ok = balls > 0 && !missing && !dropped && worst < 1000
  console.log({ clients: arrivals.length, balls, missing, dropped, worstSpreadMs: worst, result: ok ? 'PASS' : 'FAIL' })
  process.exit(ok ? 0 : 1)
}, Number(seconds) * 1000)
