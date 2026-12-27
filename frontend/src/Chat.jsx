import { useEffect, useRef, useState } from 'react'
import { api } from './api.js'

export default function Chat({ matchId, session, needLogin, onAuthError, messages }) {
  const [text, setText] = useState('')
  const [error, setError] = useState('')
  const list = useRef(null)

  useEffect(() => { list.current.scrollTop = list.current.scrollHeight }, [messages])

  const send = async (e) => {
    e.preventDefault()
    if (!session) return needLogin()
    setError('')
    try {
      await api(`/matches/${matchId}/chat`, { token: session.token, body: { text } })
      setText('')
    } catch (err) {
      setError(err.message)
      onAuthError(err)
    }
  }

  return (
    <section aria-label="Fan chat">
      <ul className="chat" ref={list} role="log">
        {!messages.length && <li className="empty">No messages yet. Say something about the match.</li>}
        {messages.map((m, i) => <li key={`${m.at}-${i}`}><b>{m.name}</b> {m.text}</li>)}
      </ul>
      {error && <p className="error" role="alert">{error}</p>}
      <form className="row" onSubmit={send}>
        <input aria-label="Message" value={text} maxLength="300" required onChange={(e) => setText(e.target.value)} />
        <button>Send</button>
      </form>
    </section>
  )
}
