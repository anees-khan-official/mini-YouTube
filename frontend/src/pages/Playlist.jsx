import { ListVideo, Pencil, Play, Trash2, X } from 'lucide-react'
import { useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import api from '../api/client.js'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Loading from '../components/Loading.jsx'
import Pagination from '../components/Pagination.jsx'
import Thumbnail from '../components/Thumbnail.jsx'
import useApi from '../hooks/useApi.js'
import { formatCount, formatViews } from '../utils/format.js'

/** The videos of one playlist, with rename, delete and remove. */
export default function Playlist() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [search, setSearch] = useSearchParams()
  const page = Math.max(Number(search.get('page')) || 1, 1)
  const url = `/me/playlists/${encodeURIComponent(id)}`
  const { data, error, loading, reload } = useApi(url, { page: page - 1, size: 20 })
  const [renaming, setRenaming] = useState(false)
  const [problem, setProblem] = useState(null)

  async function run(action) {
    setProblem(null)
    try {
      await action()
    } catch (failure) {
      setProblem(failure)
    }
  }

  function rename(event) {
    event.preventDefault()
    const name = new FormData(event.target).get('name')
    run(async () => {
      await api.put(url, { name })
      setRenaming(false)
      reload()
    })
  }

  function remove() {
    if (!window.confirm(`Delete the playlist "${data.name}"? The videos themselves stay.`)) return
    run(async () => {
      await api.delete(url)
      navigate('/playlists', { replace: true })
    })
  }

  function removeVideo(video) {
    run(async () => {
      await api.delete(`${url}/videos/${video.id}`)
      if (data.videos.items.length === 1 && page > 1) setSearch({ page: page - 1 })
      else reload()
    })
  }

  if (loading) return <Loading />
  if (error) {
    return error.response?.status === 404
      ? <EmptyState icon={ListVideo} title="Playlist not found"><Link to="/playlists" className="text-glow">Your playlists</Link></EmptyState>
      : <ErrorMessage error={error} onRetry={reload} />
  }

  const first = (page - 1) * data.videos.size
  return (
    <div className="mx-auto max-w-220">
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        {renaming ? (
          <form className="flex w-full gap-2" onSubmit={rename}>
            <input className="input" name="name" aria-label="Playlist name" defaultValue={data.name} maxLength={100} required autoFocus />
            <button className="btn btn-primary">Save</button>
            <button type="button" className="btn btn-ghost" onClick={() => setRenaming(false)}>Cancel</button>
          </form>
        ) : (
          <>
            <div className="min-w-0">
              <h1 className="wrap-anywhere">{data.name}</h1>
              <p className="text-sm text-muted">{formatCount(data.videos.totalItems, 'video')} · Private</p>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              {data.videos.items.length > 0 && (
                <Link to={`/watch/${data.videos.items[0].id}?list=${data.id}`} state={{ autoStart: true }} className="btn btn-primary btn-sm"><Play className="size-3.5 fill-current" />Play all</Link>
              )}
              <button className="btn btn-ghost btn-sm" onClick={() => setRenaming(true)}><Pencil className="size-3.5" />Rename</button>
              <button className="btn btn-ghost btn-sm text-red-500!" onClick={remove}><Trash2 className="size-3.5" />Delete</button>
            </div>
          </>
        )}
      </div>
      {problem && <div className="mb-4"><ErrorMessage error={problem} /></div>}
      {data.videos.items.length === 0 ? (
        <EmptyState icon={ListVideo} title="This playlist is empty">Press Playlist under a video to add it here.</EmptyState>
      ) : (
        <ol className="card divide-y divide-line px-3 sm:px-4">
          {data.videos.items.map((video, index) => (
            <li key={video.id} className="flex items-center gap-3 py-3">
              <span aria-hidden="true" className="w-5 text-center text-xs text-muted max-sm:hidden">{first + index + 1}</span>
              <Link to={`/watch/${video.id}?list=${data.id}`} tabIndex={-1} aria-hidden="true" className="group w-32 shrink-0 sm:w-40">
                <Thumbnail video={video} className="rounded-xl" />
              </Link>
              <div className="min-w-0 flex-1">
                <Link to={`/watch/${video.id}?list=${data.id}`} className="line-clamp-2 text-sm font-semibold wrap-anywhere">{video.title}</Link>
                <p className="mt-1 truncate text-xs text-muted">{video.uploaderName} · {formatViews(video.views)}</p>
              </div>
              <button className="icon-btn" onClick={() => removeVideo(video)} aria-label={`Remove ${video.title} from the playlist`} title="Remove from playlist"><X className="size-4.5" /></button>
            </li>
          ))}
        </ol>
      )}
      <Pagination page={page} totalPages={data.videos.totalPages} onChange={(next) => setSearch({ page: next })} />
    </div>
  )
}
