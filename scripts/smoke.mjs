// Usage: node smoke.mjs https://your-app.example  (checks the required contract on a live link)
import WebSocket from 'ws'

const base = process.argv[2] || 'http://localhost:8080'
let failed = 0
const check = (name, ok, detail = '') => {
  if (!ok) failed++
  console.log(`${ok ? 'PASS' : 'FAIL'} ${name} ${ok ? '' : detail}`)
}
const call = async (path, body, token) => {
  const res = await fetch(base + path, {
    method: body ? 'POST' : 'GET',
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }) },
    body: body && JSON.stringify(body)
  })
  return { status: res.status, body: await res.json().catch(() => ({})) }
}

check('health', (await call('/api/health')).body.status === 'ok')
const email = `smoke${Date.now()}@example.com`
check('signup', !!(await call('/api/auth/signup', { email, password: 'secret123', name: 'Smoke' })).body.token)
const token = (await call('/api/auth/login', { email, password: 'secret123' })).body.token
check('login', !!token)
check('matches', (await call('/api/matches')).status === 200)

const m = '/api/matches/demo'
const all = (await call(`${m}/balls?since=0`)).body.balls
check('balls', Array.isArray(all) && all.length > 0)
const since = all.at(-1).seq - 5
const replay = await new Promise((resolve) => {
  const ws = new WebSocket(base.replace(/^http/, 'ws') + `/ws?matchId=demo&since=${since}`)
  const got = []
  ws.on('message', (d) => { const x = JSON.parse(d); if (x.type === 'ball') got.push(x.seq) })
  setTimeout(() => { ws.close(); resolve(got) }, 7000)
})
check('websocket replay is complete and ordered',
  replay.length >= 6 && replay.every((s, i) => s === since + 1 + i), JSON.stringify(replay))

const match = (await call(m)).body
const pred = { ...match.nextOver, bucket: '6-10' }
const first = await call(`${m}/predictions`, pred, token)
check('prediction accepted', first.status === 200, JSON.stringify(first))
check('double prediction rejected', (await call(`${m}/predictions`, pred, token)).status === 409)
check('simulate is admin only', (await call(`${m}/simulate`, {}, token)).status === 403)
check('leaderboard', (await call(`${m}/leaderboard`)).status === 200)
check('chat', (await call(`${m}/chat`, { text: 'What a shot' }, token)).status === 200)
check('abuse blocked', (await call(`${m}/chat`, { text: 'you idiot' }, token)).status === 422)
let limited = false
for (let i = 0; i < 5; i++) limited ||= (await call(`${m}/chat`, { text: `go ${i}` }, token)).status === 429
check('rate limit', limited)
const answer = (await call(`${m}/ask`, { question: 'who is the top scorer?' }, token)).body.answer
check('ask', /top scorer is/i.test(answer || ''), answer)
console.log('answer:', answer)
process.exit(failed ? 1 : 0)
