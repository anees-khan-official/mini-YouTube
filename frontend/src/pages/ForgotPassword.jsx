import { useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import api from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import Captcha from '../components/Captcha.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Logo from '../components/Logo.jsx'

/** Two steps: ask for a code by email, then set a new password with it. */
export default function ForgotPassword() {
  const { user, startSession } = useAuth()
  const [sent, setSent] = useState(null) // { email, emailConfigured } once a code was asked for
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [captcha, setCaptcha] = useState(0)

  if (user) return <Navigate to="/" replace />

  async function run(action) {
    setBusy(true)
    setError(null)
    try {
      await action()
    } catch (failure) {
      setError(failure)
      setCaptcha((value) => value + 1) // each code works only once
    } finally {
      setBusy(false)
    }
  }

  function askForCode(event) {
    event.preventDefault()
    const form = Object.fromEntries(new FormData(event.target))
    run(async () => {
      const { data } = await api.post('/auth/forgot-password', form)
      setSent({ email: form.email, emailConfigured: data.emailConfigured })
    })
  }

  function setPassword(event) {
    event.preventDefault()
    const { code, newPassword, repeated } = Object.fromEntries(new FormData(event.target))
    if (newPassword !== repeated) {
      setError({ response: { data: { detail: 'The two passwords are not the same' } } })
      return
    }
    run(async () => startSession((await api.post('/auth/reset-password', { email: sent.email, code, newPassword })).data))
  }

  return (
    <div className="card mx-auto mt-4 max-w-100 p-7">
      <Logo large className="mb-4" />
      <h1>Forgot password</h1>
      {sent === null ? (
        <>
          <p className="mb-5 mt-1.5 text-sm text-muted">Enter the email of your account and we send you a 6 digit code.</p>
          <form key="ask" className="flex flex-col gap-3.5" onSubmit={askForCode}>
            <label className="field">Email<input className="input" name="email" type="email" required maxLength={150} autoComplete="email" placeholder="you@example.com" /></label>
            <Captcha version={captcha} onNew={() => setCaptcha((value) => value + 1)} />
            {error && <ErrorMessage error={error} />}
            <button className="btn btn-primary mt-1.5 h-11" disabled={busy}>{busy ? 'Please wait…' : 'Send code'}</button>
          </form>
        </>
      ) : (
        <>
          <p role="status" className="mb-5 mt-1.5 text-sm text-muted wrap-anywhere">
            If <strong className="text-fg">{sent.email}</strong> has an account, a code was {sent.emailConfigured ? 'sent to it' : 'made'}. It works for 15 minutes.
            {!sent.emailConfigured && ' Email is not set up on this server yet, so the code is written in the backend window.'}
          </p>
          <form key="set" className="flex flex-col gap-3.5" onSubmit={setPassword}>
            <label className="field">6 digit code<input className="input tracking-[0.3em]" name="code" required inputMode="numeric" pattern="\d{6}" maxLength={6} autoComplete="one-time-code" /></label>
            <label className="field">New password<input className="input" name="newPassword" type="password" required minLength={8} maxLength={72} autoComplete="new-password" /></label>
            <label className="field">Repeat new password<input className="input" name="repeated" type="password" required minLength={8} maxLength={72} autoComplete="new-password" /></label>
            {error && <ErrorMessage error={error} />}
            <button className="btn btn-primary mt-1.5 h-11" disabled={busy}>{busy ? 'Please wait…' : 'Set new password'}</button>
            <button type="button" className="btn btn-ghost" onClick={() => { setSent(null); setError(null) }}>Ask for a new code</button>
          </form>
        </>
      )}
      <p className="mt-4 text-center text-sm text-muted"><Link to="/login" className="font-semibold text-glow">Back to login</Link></p>
    </div>
  )
}
