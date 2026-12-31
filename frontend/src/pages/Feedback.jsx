import { Bug, Headset, MessageSquareWarning } from 'lucide-react'
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import api from '../api/client.js'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import { usePermissions } from '../permissions/usePermissions.js'

// what the Help page's "Contact Support" and "Report a Problem" open; the tag tells the admin which it is
const KINDS = {
  support: { title: 'Contact Support', icon: Headset, tag: '[Support] ', label: 'How can we help?', hint: 'Describe what you need help with.' },
  problem: { title: 'Report a Problem', icon: Bug, tag: '[Problem] ', label: 'What went wrong?', hint: 'What did you do, and what happened instead?' },
}
const GENERAL = { title: 'Send Feedback', icon: MessageSquareWarning, tag: '', label: 'Your message', hint: 'What is working, what is not, what is missing?' }

export default function Feedback() {
  const [params] = useSearchParams()
  const { gate } = usePermissions()
  const kind = KINDS[params.get('kind')] ?? GENERAL
  const Icon = kind.icon
  const [message, setMessage] = useState('')
  const [state, setState] = useState({})

  async function send(event) {
    event.preventDefault()
    setState({ busy: true })
    try {
      await api.post('/feedback', { message: kind.tag + message.trim() })
      setMessage('')
      setState({ sent: true })
    } catch (error) {
      setState({ error })
    }
  }

  if (gate('REPORT') === 'hide') {
    return <EmptyState title="Sending messages is switched off">An admin switched this off for accounts right now. Please come back later.</EmptyState>
  }
  if (gate('REPORT') === 'login') {
    return <EmptyState title="Sign in to write to us"><Link to="/login" state={{ from: '/feedback' }} className="text-glow">Login</Link> or <Link to="/register" className="text-glow">create an account</Link> to send a message.</EmptyState>
  }

  return (
    <div className="mx-auto max-w-160">
      <h1 className="mb-4 flex items-center gap-2.5"><Icon className="size-6 text-glow" />{kind.title}</h1>
      <form onSubmit={send} className="card flex flex-col gap-3.5 p-5">
        <label className="field">
          {kind.label}
          <textarea className="input min-h-36" value={message} onChange={(event) => { setMessage(event.target.value); setState({}) }} required maxLength={2000 - kind.tag.length} placeholder={kind.hint} />
        </label>
        {state.error && <ErrorMessage error={state.error} />}
        {state.sent && <p role="status" className="text-sm font-semibold text-emerald-500">Thank you, your feedback was sent.</p>}
        <button className="btn btn-primary self-start" disabled={state.busy || !message.trim()}>{state.busy ? 'Sending…' : 'Send'}</button>
      </form>
    </div>
  )
}
