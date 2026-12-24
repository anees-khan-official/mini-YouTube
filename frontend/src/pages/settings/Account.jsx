import { LogOut, MonitorSmartphone } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api from '../../api/client.js'
import { useAuth } from '../../auth/useAuth.js'
import ErrorMessage from '../../components/ErrorMessage.jsx'
import { Card, FormCard } from './Panel.jsx'

function Password({ name, label, autoComplete, minLength }) {
  return (
    <label className="field">
      {label}
      <input className="input" type="password" name={name} required minLength={minLength} maxLength={72} autoComplete={autoComplete} />
    </label>
  )
}

function Sessions() {
  const { startSession, logout } = useAuth()
  const [state, setState] = useState({})

  async function signOutOthers() {
    setState({})
    try {
      startSession((await api.post('/me/sign-out-others')).data)
      setState({ done: true })
    } catch (error) {
      setState({ error })
    }
  }

  return (
    <Card title="Signed-in devices" hint="Use this if you signed in somewhere that is not yours.">
      <div className="flex flex-wrap gap-2.5">
        <button className="btn btn-ghost" onClick={signOutOthers}><MonitorSmartphone className="size-4" />Sign out other devices</button>
        <button className="btn btn-ghost" onClick={logout}><LogOut className="size-4" />Logout</button>
      </div>
      {state.done && <p role="status" className="mt-3 text-sm font-semibold text-emerald-500">Every other device was signed out.</p>}
      {state.error && <div className="mt-3"><ErrorMessage error={state.error} /></div>}
    </Card>
  )
}

export default function Account() {
  const { user, updateUser, startSession, logout } = useAuth()
  const navigate = useNavigate()

  const changeEmail = async (values) => updateUser((await api.put('/me/email', values)).data)

  async function changePassword({ currentPassword, newPassword, repeat }) {
    if (newPassword !== repeat) {
      throw Object.assign(new Error(), { response: { status: 400, data: { detail: 'The two new passwords are not the same' } } })
    }
    startSession((await api.put('/me/password', { currentPassword, newPassword })).data)
  }

  async function remove(values) {
    await api.post('/me/delete', values)
    navigate('/', { replace: true })
    logout()
  }

  return (
    <>
      <FormCard title="Email" hint={`You sign in with ${user.email}`} button="Change email" done="Your email was changed." reset onSave={changeEmail}>
        <label className="field">New email<input className="input" type="email" name="email" required maxLength={150} autoComplete="email" /></label>
        <Password name="password" label="Your password" autoComplete="current-password" />
      </FormCard>

      <FormCard title="Password" hint="Changing it signs out your other devices." button="Change password" done="Your password was changed." reset onSave={changePassword}>
        <Password name="currentPassword" label="Current password" autoComplete="current-password" />
        <Password name="newPassword" label="New password (8 or more characters)" autoComplete="new-password" minLength={8} />
        <Password name="repeat" label="New password again" autoComplete="new-password" minLength={8} />
      </FormCard>

      <Sessions />

      <FormCard danger title="Delete account" hint="Removes your account, your videos, likes and subscriptions. This cannot be undone." button="Delete my account" onSave={remove}>
        <Password name="password" label="Your password, to confirm" autoComplete="current-password" />
        <label className="flex items-center gap-2.5 text-sm">
          <input type="checkbox" required className="size-4 accent-red-600" />
          I understand that my videos will be deleted for good
        </label>
      </FormCard>
    </>
  )
}
