import { Pencil, RefreshCw, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import api from '../api/client.js'
import { uploadThumbnail } from '../api/thumbnail.js'
import CategorySelect from '../components/CategorySelect.jsx'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Loading from '../components/Loading.jsx'
import Pagination from '../components/Pagination.jsx'
import Thumbnail from '../components/Thumbnail.jsx'
import ThumbnailField from '../components/ThumbnailField.jsx'
import useApi from '../hooks/useApi.js'
import { usePermissions } from '../permissions/usePermissions.js'
import { useCategoryLabel } from '../utils/categories.js'
import { formatDate, formatSize, formatViews, statusLabels } from '../utils/format.js'

const badges = {
  READY: 'bg-green-500/15 text-green-500',
  PENDING: 'bg-amber-500/15 text-amber-500',
  PROCESSING: 'bg-amber-500/15 text-amber-500',
  FAILED: 'bg-red-500/15 text-red-500',
}

function VideoRow({ video, onChanged, onDeleted }) {
  const categoryLabel = useCategoryLabel()
  const [editing, setEditing] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [picture, setPicture] = useState(null)

  function stopEditing() {
    setEditing(false)
    setPicture(null)
    setError(null)
  }

  async function run(action) {
    setBusy(true)
    setError(null)
    try {
      await action()
    } catch (failure) {
      setError(failure)
    } finally {
      setBusy(false)
    }
  }

  function save(event) {
    event.preventDefault()
    const form = Object.fromEntries(new FormData(event.target))
    run(async () => {
      await api.put(`/videos/${video.id}`, form)
      if (picture) await uploadThumbnail(video.id, picture)
      stopEditing()
      onChanged()
    })
  }

  function removeThumbnail() {
    run(async () => {
      await api.delete(`/videos/${video.id}/thumbnail`)
      setPicture(null)
      onChanged()
    })
  }

  function reprocess() {
    run(async () => {
      await api.post(`/videos/${video.id}/reprocess`)
      onChanged()
    })
  }

  function remove() {
    if (!window.confirm(`Delete "${video.title}"? This cannot be undone.`)) return
    run(async () => {
      await api.delete(`/videos/${video.id}`)
      onDeleted()
    })
  }

  return (
    <div className="video-row flex flex-col gap-3.5 py-4 sm:flex-row">
      <Link to={`/watch/${video.id}`} tabIndex={-1} aria-hidden="true" className="group sm:w-44 sm:shrink-0 sm:self-start">
        <Thumbnail video={video} className="rounded-xl" />
      </Link>
      {editing ? (
        <form className="flex min-w-0 flex-1 flex-col gap-3" onSubmit={save}>
          <label className="field">Title<input className="input" name="title" defaultValue={video.title} required maxLength={255} /></label>
          <CategorySelect defaultValue={video.category} />
          <label className="field">Description<textarea className="input" name="description" defaultValue={video.description ?? ''} maxLength={5000} rows={4} /></label>
          <ThumbnailField file={picture} current={video.thumbnailUrl} onChange={setPicture} disabled={busy} />
          {video.customThumbnail && !picture && (
            <button type="button" className="btn btn-ghost btn-sm self-start" onClick={removeThumbnail} disabled={busy}>Use the picture from the video</button>
          )}
          {error && <ErrorMessage error={error} />}
          <div className="flex gap-2">
            <button className="btn btn-primary btn-sm" disabled={busy}>Save</button>
            <button type="button" className="btn btn-ghost btn-sm" onClick={stopEditing}>Cancel</button>
          </div>
        </form>
      ) : (
        <div className="min-w-0 flex-1">
          <Link to={`/watch/${video.id}`} className="text-sm font-semibold wrap-anywhere">{video.title}</Link>
          <p className="mt-1.5 flex flex-wrap items-center gap-2 text-xs text-muted">
            <span className={`rounded-full px-2.5 py-1 font-semibold ${badges[video.processingStatus]}`}>{statusLabels[video.processingStatus]}</span>
            {video.durationSeconds != null && video.durationSeconds < 60 && <span className="rounded-full bg-accent/15 px-2.5 py-1 font-semibold text-glow">Short</span>}
            {categoryLabel(video.category)} · {formatViews(video.views)} · {formatDate(video.createdAt)} · {formatSize(video.fileSize)}
          </p>
          {video.processingError && <p className="mt-1.5 text-xs text-red-500">{video.processingError}</p>}
          {error && <div className="mt-2"><ErrorMessage error={error} /></div>}
          <div className="mt-2.5 flex flex-wrap gap-2">
            {video.processingStatus === 'FAILED' && (
              <button className="btn btn-primary btn-sm" onClick={reprocess} disabled={busy}><RefreshCw className="size-3.5" />Process again</button>
            )}
            <button className="btn btn-ghost btn-sm" onClick={() => setEditing(true)}><Pencil className="size-3.5" />Edit</button>
            <button className="btn btn-ghost btn-sm text-red-500!" onClick={remove} disabled={busy}><Trash2 className="size-3.5" />Delete</button>
          </div>
        </div>
      )}
    </div>
  )
}

export default function MyVideos() {
  const { gate } = usePermissions()
  const [params, setParams] = useSearchParams()
  const page = Math.max(Number(params.get('page')) || 1, 1)
  const { data, error, loading, reload } = useApi('/videos/my-videos', { page: page - 1, size: 10 })
  const processing = data?.items.some((v) => v.processingStatus === 'PENDING' || v.processingStatus === 'PROCESSING')

  // Keep statuses fresh while something is still being processed
  useEffect(() => {
    if (!processing) return undefined
    const timer = setInterval(reload, 10000)
    return () => clearInterval(timer)
  }, [processing, reload])

  function afterDelete() {
    if (data.items.length === 1 && page > 1) setParams({ page: page - 1 })
    else reload()
  }

  return (
    <div className="mx-auto max-w-220">
      <h1 className="mb-5">Your Videos</h1>
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data?.items.length === 0 && (
        <EmptyState title="You have not uploaded anything yet">
          {gate('UPLOAD') !== 'hide' && <Link to="/upload" className="btn btn-primary mt-2">Upload a video</Link>}
        </EmptyState>
      )}
      {data?.items.length > 0 && (
        <>
          <div className="card divide-y divide-line px-4">
            {data.items.map((video) => (
              <VideoRow key={video.id} video={video} onChanged={reload} onDeleted={afterDelete} />
            ))}
          </div>
          <Pagination page={page} totalPages={data.totalPages} onChange={(next) => setParams({ page: next })} />
        </>
      )}
    </div>
  )
}
