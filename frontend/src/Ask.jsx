import { useState } from 'react'
import { api } from './api.js'

const Speech = window.SpeechRecognition || window.webkitSpeechRecognition

export default function Ask({ matchId, session, needLogin, onAuthError }) {
  const [question, setQuestion] = useState('')
  const [answer, setAnswer] = useState('')
  const [busy, setBusy] = useState(false)
  const [listening, setListening] = useState(false)

  const ask = async (q) => {
    if (!session) return needLogin()
    setBusy(true); setAnswer('')
    try {
      const res = await api(`/matches/${matchId}/ask`, { token: session.token, body: { question: q } })
      setAnswer(res.answer)
      if (window.speechSynthesis) speechSynthesis.speak(new SpeechSynthesisUtterance(res.answer))
    } catch (e) {
      setAnswer(e.message)
      onAuthError(e)
    } finally {
      setBusy(false)
    }
  }

  const listen = () => {
    if (!session) return needLogin()
    const rec = new Speech()
    rec.lang = 'en-IN'
    rec.onresult = (e) => {
      const said = e.results[0][0].transcript
      setQuestion(said)
      ask(said)
    }
    rec.onend = () => setListening(false)
    setListening(true)
    rec.start()
  }

  return (
    <section aria-label="Ask the match">
      <form className="row" onSubmit={(e) => { e.preventDefault(); ask(question) }}>
        <input aria-label="Your question" placeholder="Who is the top scorer?" value={question} maxLength="200" required
          onChange={(e) => setQuestion(e.target.value)} />
        <button disabled={busy}>{busy ? '…' : 'Ask'}</button>
      </form>
      {Speech && <button className="ghost" onClick={listen} disabled={listening}>{listening ? 'Listening…' : 'Ask by voice'}</button>}
      <p className="answer" aria-live="polite">{answer}</p>
    </section>
  )
}
