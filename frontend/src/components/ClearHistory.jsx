import { Trash2 } from 'lucide-react'
import { useState } from 'react'
import api from '../api/client.js'
import ErrorMessage from './ErrorMessage.jsx'

/** Asks once more before the history is removed. */
export default function ClearHistory({ onCleared }) {
  const [asking, setAsking] = useState(false)
  const [error, setError] = useState(null)

  async function clear() {
    setError(null)
    try {
      await api.delete('/me/history')
      setAsking(false)
      onCleared?.()
    } catch (failure) {
      setError(failure)
    }
  }

  return (
    <div className="flex flex-wrap items-center gap-2">
      {error && <ErrorMessage error={error} />}
      {asking ? (
        <>
          <span className="text-sm text-muted">Remove your whole history?</span>
          <button className="btn btn-primary btn-sm" onClick={clear}>Yes, clear it</button>
          <button className="btn btn-ghost btn-sm" onClick={() => setAsking(false)}>Cancel</button>
        </>
      ) : (
        <button className="btn btn-ghost btn-sm" onClick={() => setAsking(true)}><Trash2 className="size-3.5" />Clear history</button>
      )}
    </div>
  )
}
