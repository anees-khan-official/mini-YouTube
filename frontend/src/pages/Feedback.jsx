import { MessageSquareWarning } from 'lucide-react'
import { useState } from 'react'
import api from '../api/client.js'
import ErrorMessage from '../components/ErrorMessage.jsx'

export default function Feedback() {
  const [message, setMessage] = useState('')
  const [state, setState] = useState({})

  async function send(event) {
    event.preventDefault()
    setState({ busy: true })
    try {
      await api.post('/feedback', { message })
      setMessage('')
      setState({ sent: true })
    } catch (error) {
      setState({ error })
    }
  }

  return (
    <div className="mx-auto max-w-160">
      <h1 className="mb-4 flex items-center gap-2.5"><MessageSquareWarning className="size-6 text-glow" />Send Feedback</h1>
      <form onSubmit={send} className="card flex flex-col gap-3.5 p-5">
        <label className="field">
          Your message
          <textarea className="input min-h-36" value={message} onChange={(event) => { setMessage(event.target.value); setState({}) }} required maxLength={2000} placeholder="What is working, what is not, what is missing?" />
        </label>
        {state.error && <ErrorMessage error={state.error} />}
        {state.sent && <p role="status" className="text-sm font-semibold text-emerald-500">Thank you, your feedback was sent.</p>}
        <button className="btn btn-primary self-start" disabled={state.busy || !message.trim()}>{state.busy ? 'Sending…' : 'Send'}</button>
      </form>
    </div>
  )
}
