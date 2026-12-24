import { Check, ShieldCheck, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import api from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Loading from '../components/Loading.jsx'
import Pagination from '../components/Pagination.jsx'
import Thumbnail from '../components/Thumbnail.jsx'
import useApi from '../hooks/useApi.js'
import { formatAge, formatCount } from '../utils/format.js'
import { REPORT_REASONS } from '../utils/reports.js'

function Reported({ video, reports, onDone }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  async function run(url) {
    setBusy(true)
    setError(null)
    try {
      await api.delete(url)
      onDone()
    } catch (failure) {
      setError(failure)
      setBusy(false)
    }
  }

  function remove() {
    if (window.confirm(`Delete "${video.title}" by ${video.uploaderName}? This cannot be undone.`)) run(`/videos/${video.id}`)
  }

  return (
    <article className="card flex flex-col gap-4 p-4 sm:flex-row">
      <Link to={`/watch/${video.id}`} tabIndex={-1} aria-hidden="true" className="group sm:w-48 sm:shrink-0 sm:self-start">
        <Thumbnail video={video} className="rounded-xl" />
      </Link>
      <div className="min-w-0 flex-1">
        <Link to={`/watch/${video.id}`} className="text-sm font-semibold wrap-anywhere">{video.title}</Link>
        <p className="mt-1 text-xs text-muted">
          by <Link to={`/channel/${video.uploaderId}`} className="font-semibold">{video.uploaderName}</Link> · {formatCount(reports.length, 'report')}
        </p>
        <ul className="mt-2.5 flex max-h-48 flex-col gap-2 overflow-y-auto">
          {reports.map((report, index) => (
            <li key={index} className="rounded-lg bg-surface2 px-3 py-2 text-xs">
              <strong>{REPORT_REASONS[report.reason]}</strong>
              <span className="text-muted"> · {report.reporterName} · {formatAge(report.createdAt)}</span>
              {report.details && <p className="mt-1 text-muted wrap-anywhere">{report.details}</p>}
            </li>
          ))}
        </ul>
        {error && <div className="mt-2"><ErrorMessage error={error} /></div>}
        <div className="mt-3 flex flex-wrap gap-2">
          <button className="btn btn-ghost btn-sm text-red-500!" onClick={remove} disabled={busy}><Trash2 className="size-3.5" />Delete video</button>
          <button className="btn btn-ghost btn-sm" onClick={() => run(`/admin/reports/${video.id}`)} disabled={busy}><Check className="size-3.5" />Keep video</button>
        </div>
      </div>
    </article>
  )
}

function Reports() {
  const [search, setSearch] = useSearchParams()
  const page = Math.max(Number(search.get('page')) || 1, 1)
  const { data, error, loading, reload } = useApi('/admin/reports', { page: page - 1 })

  function done() {
    if (data.items.length === 1 && page > 1) setSearch({ page: page - 1 })
    else reload()
  }

  return (
    <>
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data?.items.length === 0 && <EmptyState icon={ShieldCheck} title="No reports">Reported videos appear here.</EmptyState>}
      <div className="flex flex-col gap-4">
        {data?.items.map(({ video, reports }) => <Reported key={video.id} video={video} reports={reports} onDone={done} />)}
      </div>
      {data && <Pagination page={page} totalPages={data.totalPages} onChange={(next) => setSearch({ page: next })} />}
    </>
  )
}

/** The reported videos. The server checks the role again on every request. */
export default function Admin() {
  const { user } = useAuth()
  return (
    <div className="mx-auto max-w-220">
      <h1 className="mb-4 flex items-center gap-2.5"><ShieldCheck className="size-6 text-glow" />Admin panel</h1>
      {user.role === 'ADMIN' ? <Reports /> : <EmptyState icon={ShieldCheck} title="Only for admins" />}
    </div>
  )
}
