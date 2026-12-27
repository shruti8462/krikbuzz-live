import { useEffect, useRef, useState } from 'react'
import { api } from './api.js'
import { useMatch } from './useMatch.js'
import Account from './Account.jsx'
import Ask from './Ask.jsx'
import Chat from './Chat.jsx'
import Predict from './Predict.jsx'
import Scorecard from './Scorecard.jsx'

const TABS = ['Feed', 'Predict', 'Chat', 'Ask', 'Scorecard']

const loadSession = () => {
  try { return JSON.parse(localStorage.getItem('session')) } catch { return null }
}

const chip = (b) => (b.wicket ? 'W' : b.extraType === 'wide' ? 'Wd' : b.extraType === 'noball' ? 'Nb' : b.runs)

export default function App() {
  const [matchId, setMatchId] = useState('demo')
  const [tab, setTab] = useState('Feed')
  const [session, setSession] = useState(loadSession)
  const [showAuth, setShowAuth] = useState(false)
  const [alerts, setAlerts] = useState(false)
  const match = useMatch(matchId)
  const latest = match.balls[match.balls.length - 1]
  const alerted = useRef(0)

  const saveSession = (next) => {
    setSession(next)
    try {
      next ? localStorage.setItem('session', JSON.stringify(next)) : localStorage.removeItem('session')
    } catch { /* private mode: stay signed in for this tab only */ }
  }
  // An expired token logs the fan out and asks them to sign in again.
  const onAuthError = (e) => {
    if (e.status === 401) { saveSession(null); setShowAuth(true) }
  }

  useEffect(() => {
    if (alerts && latest?.wicket && latest.seq > alerted.current && Notification.permission === 'granted') {
      alerted.current = latest.seq
      navigator.serviceWorker?.ready.then((reg) =>
        reg.showNotification('Wicket!', { body: `${latest.batter} is out. ${latest.battingTeam} ${latest.score}/${latest.wickets}` }))
    }
  }, [alerts, latest])

  const toggleAlerts = async () => {
    if (!alerts && (await Notification.requestPermission()) !== 'granted') return
    alerted.current = latest?.seq || 0
    setAlerts(!alerts)
  }

  const shared = { matchId, session, onAuthError, needLogin: () => setShowAuth(true) }

  return (
    <div className="app">
      <header>
        <h1>Krikbuzz Live</h1>
        <select aria-label="Match" value={matchId} onChange={(e) => setMatchId(e.target.value)}>
          <option value="demo">Live demo</option>
          <option value="practice">Practice</option>
        </select>
        {session
          ? <button onClick={() => saveSession(null)}>Log out</button>
          : <button onClick={() => setShowAuth(true)}>Log in</button>}
      </header>

      <main>
        <section className="board" aria-label="Scoreboard">
          <p className={`status ${match.status}`} role="status">
            {match.status === 'live' ? 'Live' : match.status === 'reconnecting' ? 'Reconnecting…' : match.status === 'offline' ? 'Offline' : 'Connecting…'}
          </p>
          {latest ? (
            <>
              <p className="team">{latest.battingTeam} · Innings {latest.innings}</p>
              <p className="score" aria-live="polite">{latest.score}/{latest.wickets} <span>({latest.overs} ov)</span></p>
              <p>Run rate {latest.runRate.toFixed(2)}
                {latest.innings === 2 && latest.score < latest.target && ` · Needs ${latest.target - latest.score} to win`}</p>
              <ul className="chips" aria-label="This over">
                {match.balls.filter((b) => b.over === latest.over && b.innings === latest.innings && b.game === latest.game)
                  .map((b) => <li key={b.seq} className={b.wicket ? 'w' : b.batRuns >= 4 ? 'big' : ''}>{chip(b)}</li>)}
              </ul>
            </>
          ) : (
            <p className="empty">{match.error || (match.ready ? 'No balls bowled yet.' : 'Loading match…')}</p>
          )}
          {'Notification' in window && (
            <button className="ghost" aria-pressed={alerts} onClick={toggleAlerts}>
              Wicket alerts {alerts ? 'on' : 'off'}
            </button>
          )}
        </section>

        <nav aria-label="Sections">
          {TABS.map((t) => (
            <button key={t} aria-current={tab === t ? 'page' : undefined} onClick={() => setTab(t)}>{t}</button>
          ))}
        </nav>

        {tab === 'Feed' && (
          <section aria-label="Ball by ball">
            {match.summaries.map((s) => <p key={s.innings} className="summary">{s.text}</p>)}
            {!match.balls.length && <p className="empty">Waiting for the first ball.</p>}
            <ol className="feed">
              {[...match.balls].reverse().map((b) => (
                <li key={b.seq}>
                  <span className="over">{b.over - 1}.{b.ball}</span>
                  <span className={`run ${b.wicket ? 'w' : b.batRuns >= 4 ? 'big' : ''}`}>{chip(b)}</span>
                  <span>{b.commentary}</span>
                </li>
              ))}
            </ol>
          </section>
        )}
        {tab === 'Predict' && <Predict {...shared} latest={latest} board={match.board} />}
        {tab === 'Chat' && <Chat {...shared} messages={match.chat} />}
        {tab === 'Ask' && <Ask {...shared} />}
        {tab === 'Scorecard' && <Scorecard matchId={matchId} seq={latest?.seq} />}
      </main>

      {showAuth && <Account onClose={() => setShowAuth(false)} onSession={(s) => { saveSession(s); setShowAuth(false) }} api={api} />}
    </div>
  )
}
