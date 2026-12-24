import { CircleCheck } from 'lucide-react'
import { useState } from 'react'
import api from '../api/client.js'
import { REPORT_REASONS } from '../utils/reports.js'
import ErrorMessage from './ErrorMessage.jsx'
import Modal from './Modal.jsx'

export default function ReportDialog({ videoId, onClose }) {
  const [reason, setReason] = useState('')
  const [details, setDetails] = useState('')
  const [busy, setBusy] = useState(false)
  const [sent, setSent] = useState(false)
  const [error, setError] = useState(null)

  async function submit(event) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await api.post(`/videos/${videoId}/report`, { reason, details })
      setSent(true)
    } catch (failure) {
      setError(failure)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal title="Report video" onClose={onClose}>
      {sent ? (
        <div role="status" className="flex flex-col items-center gap-3 py-3 text-center text-sm">
          <CircleCheck className="size-10 text-green-500" />
          Thank you. An admin will look at this video.
          <button className="btn btn-primary" onClick={onClose}>Close</button>
        </div>
      ) : (
        <form className="flex flex-col gap-3" onSubmit={submit}>
          <fieldset className="flex flex-col gap-1">
            <legend className="mb-1 text-sm text-muted">What is wrong with it?</legend>
            {Object.entries(REPORT_REASONS).map(([value, label]) => (
              <label key={value} className="menu-item">
                <input type="radio" name="reason" value={value} checked={reason === value} onChange={() => setReason(value)} className="size-4 accent-accent" required />
                {label}
              </label>
            ))}
          </fieldset>
          <label className="field">
            Details (optional)
            <textarea className="input" value={details} onChange={(event) => setDetails(event.target.value)} maxLength={500} rows={3} />
          </label>
          {error && <ErrorMessage error={error} />}
          <button className="btn btn-primary" disabled={busy || !reason}>Send report</button>
        </form>
      )}
    </Modal>
  )
}
