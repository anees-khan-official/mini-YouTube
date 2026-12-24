import { TriangleAlert } from 'lucide-react'
import { errorMessage } from '../api/client.js'

export default function ErrorMessage({ error, onRetry }) {
  return (
    <div role="alert" className="flex flex-wrap items-center gap-3 rounded-xl border border-red-500/30 bg-red-500/10 px-4 py-3 text-sm font-normal text-red-500">
      <TriangleAlert className="size-4 shrink-0" />
      <span className="flex-1">{errorMessage(error)}</span>
      {onRetry && <button onClick={onRetry} className="btn btn-ghost btn-sm">Try again</button>}
    </div>
  )
}
