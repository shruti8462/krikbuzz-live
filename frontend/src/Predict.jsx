import { useEffect, useState } from 'react'
import { api } from './api.js'

export default function Predict({ matchId, session, needLogin, onAuthError, latest, board }) {
  const [open, setOpen] = useState(null)
  const [note, setNote] = useState('')

  // The server decides which over is open; refresh it after every ball.
  useEffect(() => {
    api(`/matches/${matchId}`).then((m) => setOpen(m.nextOver)).catch(() => setOpen(null))
  }, [matchId, latest?.seq])

  const predict = async (bucket) => {
    if (!session) return needLogin()
    try {
      await api(`/matches/${matchId}/predictions`, { token: session.token, body: { ...open, bucket } })
      setNote(`Saved: ${bucket} runs in over ${open.over}.`)
    } catch (e) {
      setNote(e.message)
      onAuthError(e)
    }
  }

  return (
    <section aria-label="Predictions">
      {open ? (
        <>
          <h2>Runs in over {open.over}{latest && open.innings !== latest.innings ? ' of the next innings' : ''}?</h2>
          <div className="buckets">
            {['0-5', '6-10', '11+'].map((b) => <button key={b} onClick={() => predict(b)}>{b}</button>)}
          </div>
          <p className="hint">Locks when the over starts. 10 points if right, 3 if one bucket away.</p>
        </>
      ) : <p className="empty">Loading the next over…</p>}
      <p role="status">{note}</p>
      <h2>Leaderboard</h2>
      {board.length ? (
        <table>
          <thead><tr><th>#</th><th>Fan</th><th>Points</th></tr></thead>
          <tbody>{board.map((r, i) => <tr key={r.userId}><td>{i + 1}</td><td>{r.name}</td><td>{r.points}</td></tr>)}</tbody>
        </table>
      ) : <p className="empty">No predictions yet. Be the first.</p>}
    </section>
  )
}
