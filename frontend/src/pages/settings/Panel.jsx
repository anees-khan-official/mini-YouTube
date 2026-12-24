import { useState } from 'react'
import ErrorMessage from '../../components/ErrorMessage.jsx'

/** A card with a heading. */
export function Card({ title, hint, children, danger = false }) {
  return (
    <section className={`card mb-4 p-5 ${danger ? 'border-red-500/50' : ''}`}>
      <h2 className={`font-bold ${danger ? 'text-red-500' : ''}`}>{title}</h2>
      {hint && <p className="mt-1 text-sm text-muted">{hint}</p>}
      <div className="mt-4">{children}</div>
    </section>
  )
}

/**
 * A card with a form. onSave gets the typed values; done is the message shown afterwards.
 * reset empties the fields, for passwords.
 */
export function FormCard({ title, hint, button, done, reset, onSave, danger, children }) {
  const [state, setState] = useState({})

  async function submit(event) {
    event.preventDefault()
    const form = event.target
    setState({ busy: true })
    try {
      await onSave(Object.fromEntries(new FormData(form)), form)
      if (reset) form.reset()
      setState({ saved: true })
    } catch (error) {
      setState({ error })
    }
  }

  return (
    <Card title={title} hint={hint} danger={danger}>
      <form onSubmit={submit} onChange={() => state.saved && setState({})} className="flex flex-col gap-3.5">
        {children}
        {state.error && <ErrorMessage error={state.error} />}
        {state.saved && <p role="status" className="text-sm font-semibold text-emerald-500">{done}</p>}
        <button className={`btn self-start ${danger ? 'bg-red-600 text-white hover:brightness-110' : 'btn-primary'}`} disabled={state.busy}>
          {state.busy ? 'Please wait…' : button}
        </button>
      </form>
    </Card>
  )
}
