import { useEffect, useRef, useState } from 'react'

export default function Account({ onClose, onSession, api }) {
  const [signup, setSignup] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const dialog = useRef(null)

  // The native dialog traps focus and closes on Escape.
  useEffect(() => { if (!dialog.current.open) dialog.current.showModal() }, [])

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true); setError('')
    try {
      const body = Object.fromEntries(new FormData(e.target))
      onSession(await api(signup ? '/auth/signup' : '/auth/login', { body }))
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <dialog ref={dialog} onClose={onClose} aria-labelledby="auth-title">
      <form onSubmit={submit}>
        <h2 id="auth-title">{signup ? 'Create account' : 'Log in'}</h2>
        {signup && <label>Name<input name="name" required maxLength="60" autoComplete="name" /></label>}
        <label>Email<input name="email" type="email" required autoComplete="email" /></label>
        <label>Password<input name="password" type="password" required minLength="6" autoComplete={signup ? 'new-password' : 'current-password'} /></label>
        {error && <p className="error" role="alert">{error}</p>}
        <button disabled={busy}>{busy ? 'Please wait…' : signup ? 'Sign up' : 'Log in'}</button>
        <button type="button" className="ghost" onClick={() => setSignup(!signup)}>
          {signup ? 'I already have an account' : 'Create an account'}
        </button>
        <button type="button" className="ghost" onClick={onClose}>Close</button>
      </form>
    </dialog>
  )
}
