import { useEffect, useState } from 'react'
import { api } from './api.js'

export default function Scorecard({ matchId, seq }) {
  const [card, setCard] = useState(null)
  const [error, setError] = useState('')
  // Refresh roughly once an over rather than on every ball.
  const tick = Math.floor((seq || 0) / 6)

  useEffect(() => {
    api(`/matches/${matchId}/scorecard`)
      .then((c) => { setCard(c); setError('') })
      .catch((e) => setError(e.message))
  }, [matchId, tick])

  if (!card) return <p className="empty">{error || 'Loading scorecard…'}</p>
  if (!card.innings.length) return <p className="empty">No balls bowled yet.</p>
  return card.innings.map((inn) => (
    <section key={inn.innings} aria-label={`${inn.team} scorecard`}>
      <h2>{inn.team}</h2>
      <table>
        <thead><tr><th>Batter</th><th>R</th><th>B</th><th>4s</th><th>6s</th></tr></thead>
        <tbody>{inn.batting.map((p) => (
          <tr key={p.name}><td>{p.name}{p.out ? '' : ' *'}</td><td>{p.runs}</td><td>{p.balls}</td><td>{p.fours}</td><td>{p.sixes}</td></tr>
        ))}</tbody>
      </table>
      <table>
        <thead><tr><th>Bowler</th><th>O</th><th>R</th><th>W</th></tr></thead>
        <tbody>{inn.bowling.map((p) => (
          <tr key={p.name}><td>{p.name}</td><td>{Math.floor(p.legalBalls / 6)}.{p.legalBalls % 6}</td><td>{p.runs}</td><td>{p.wickets}</td></tr>
        ))}</tbody>
      </table>
    </section>
  ))
}
