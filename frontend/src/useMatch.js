import { useEffect, useRef, useState } from 'react'
import { api } from './api.js'

const merge = (list, ball) => (list.some((b) => b.seq === ball.seq) ? list : [...list, ball].slice(-120))

/**
 * Live match state. `lastSeq` is the only thing needed to recover from a lost network:
 * every reconnect asks for ?since=lastSeq and the server replays what was missed, in order.
 */
export function useMatch(matchId) {
  const [balls, setBalls] = useState([])
  const [chat, setChat] = useState([])
  const [board, setBoard] = useState([])
  const [summaries, setSummaries] = useState([])
  const [status, setStatus] = useState('connecting')
  const [error, setError] = useState('')
  const [ready, setReady] = useState(false)
  const lastSeq = useRef(0)

  useEffect(() => {
    let socket, retry, heartbeat
    let closed = false
    let attempt = 0
    let lastHeard = Date.now()
    setBalls([]); setChat([]); setBoard([]); setSummaries([]); setReady(false); setError('')
    lastSeq.current = 0

    const connect = () => {
      if (closed) return
      const proto = location.protocol === 'https:' ? 'wss' : 'ws'
      socket = new WebSocket(`${proto}://${location.host}/ws?matchId=${matchId}&since=${lastSeq.current}`)
      lastHeard = Date.now()
      let first = true // the server may have pruned very old balls, so the first one can jump
      socket.onopen = () => { attempt = 0; setStatus('live') }
      socket.onclose = () => {
        if (closed) return
        setStatus('reconnecting')
        retry = setTimeout(connect, Math.min(1000 * 2 ** attempt++, 10000) * (0.5 + Math.random()))
      }
      socket.onmessage = (event) => {
        lastHeard = Date.now()
        const msg = JSON.parse(event.data)
        if (msg.type === 'ball') {
          if (msg.seq <= lastSeq.current) return
          // A hole in the sequence means something was lost: reconnect and replay.
          if (!first && msg.seq > lastSeq.current + 1) return socket.close()
          first = false
          lastSeq.current = msg.seq
          setBalls((list) => merge(list, msg))
        } else if (msg.type === 'commentary') {
          setBalls((list) => list.map((b) => (b.seq === msg.seq ? { ...b, commentary: msg.commentary } : b)))
        } else if (msg.type === 'chat') {
          setChat((list) => [...list, msg].slice(-100))
        } else if (msg.type === 'leaderboard') {
          setBoard(msg.leaderboard)
        } else if (msg.type === 'summary') {
          setSummaries((list) => [...list.filter((s) => s.innings !== msg.innings), msg])
        }
      }
    }

    const load = async () => {
      try {
        const match = await api(`/matches/${matchId}`)
        // Start a few overs back instead of replaying the whole history.
        lastSeq.current = Math.max(0, match.latestSeq - 36)
        const [c, l, s] = await Promise.all([
          api(`/matches/${matchId}/chat`), api(`/matches/${matchId}/leaderboard`), api(`/matches/${matchId}/scorecard`)
        ])
        if (closed) return
        setChat(c.messages); setBoard(l.leaderboard); setSummaries(s.summaries); setReady(true)
        connect()
      } catch (e) {
        if (closed) return
        setError(e.message || 'Could not load the match')
        setStatus('offline')
        retry = setTimeout(load, 5000)
      }
    }
    load()

    heartbeat = setInterval(() => {
      if (socket?.readyState !== WebSocket.OPEN) return
      if (Date.now() - lastHeard > 30000) socket.close()
      else socket.send('ping')
    }, 10000)
    const offline = () => socket?.close()
    window.addEventListener('offline', offline)

    return () => {
      closed = true
      clearTimeout(retry); clearInterval(heartbeat)
      window.removeEventListener('offline', offline)
      socket?.close()
    }
  }, [matchId])

  return { balls, chat, board, summaries, status, error, ready }
}
