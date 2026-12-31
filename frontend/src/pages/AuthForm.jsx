import { useState } from 'react'
import { Link, Navigate, useLocation } from 'react-router-dom'
import EmptyState from '../components/EmptyState.jsx'
import { useSite } from '../site/useSite.js'
import { useAuth } from '../auth/useAuth.js'
import Captcha from '../components/Captcha.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Logo from '../components/Logo.jsx'

const link = 'font-semibold text-glow'

/** Used for both login and registration. */
export default function AuthForm({ mode }) {
  const isRegister = mode === 'register'
  const { user, member, login, register } = useAuth()
  const { site } = useSite()
  const location = useLocation()
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [code, setCode] = useState(0)

  // an admin who logs in lands on the admin panel, unless they came here from another page
  if (member) return <Navigate to={location.state?.from ?? (user.role === 'ADMIN' ? '/admin' : '/')} replace />

  async function submit(event) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await (isRegister ? register : login)(Object.fromEntries(new FormData(event.target)))
    } catch (failure) {
      setError(failure)
      setBusy(false)
      setCode((v) => v + 1) // each code works only once
    }
  }

  if (isRegister && !site.registrationOpen) {
    return <EmptyState title="New accounts are closed"><Link to="/login" className="text-glow">Sign in</Link> if you already have an account.</EmptyState>
  }

  return (
    <div className="card mx-auto mt-4 max-w-100 p-7">
      <Logo large className="mb-4" />
      <h1>{isRegister ? 'Create account' : 'Welcome back'}</h1>
      <p className="mb-5 mt-1.5 text-sm text-muted">
        {isRegister ? 'Join to upload and share your videos.' : 'Sign in to upload and manage your videos.'}
      </p>
      <form className="flex flex-col gap-3.5" onSubmit={submit}>
        {isRegister && (
          <label className="field">Name<input className="input" name="name" required maxLength={150} autoComplete="name" /></label>
        )}
        <label className="field">Email<input className="input" name="email" type="email" required maxLength={150} autoComplete="email" placeholder="you@example.com" /></label>
        <label className="field">
          Password
          <input
            className="input"
            name="password"
            type="password"
            required
            minLength={isRegister ? 8 : undefined}
            maxLength={72}
            autoComplete={isRegister ? 'new-password' : 'current-password'}
          />
        </label>
        {!isRegister && <Link to="/forgot-password" className={`-mt-1.5 self-end text-xs ${link}`}>Forgot password?</Link>}
        <Captcha version={code} onNew={() => setCode((v) => v + 1)} />
        {error && <ErrorMessage error={error} />}
        <button className="btn btn-primary mt-1.5 h-11" disabled={busy}>{busy ? 'Please wait…' : isRegister ? 'Register' : 'Login'}</button>
      </form>
      <p className="mt-4 text-center text-sm text-muted">
        {isRegister
          ? <>Already have an account? <Link to="/login" state={location.state} className={link}>Login</Link></>
          : <>New here? <Link to="/register" state={location.state} className={link}>Create an account</Link></>}
      </p>
    </div>
  )
}
