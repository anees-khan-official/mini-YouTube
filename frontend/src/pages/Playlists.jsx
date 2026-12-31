import { ListVideo, Plus } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import api from '../api/client.js'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Loading from '../components/Loading.jsx'
import useApi from '../hooks/useApi.js'
import { usePermissions } from '../permissions/usePermissions.js'
import { formatCount } from '../utils/format.js'

/** All playlists of the account. */
export default function Playlists() {
  const { data, error, loading, reload } = useApi('/me/playlists')
  const { gate } = usePermissions()
  const [name, setName] = useState('')
  const [busy, setBusy] = useState(false)
  const [problem, setProblem] = useState(null)

  async function create(event) {
    event.preventDefault()
    setBusy(true)
    setProblem(null)
    try {
      await api.post('/me/playlists', { name })
      setName('')
      reload()
    } catch (failure) {
      setProblem(failure)
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <h1 className="flex items-center gap-2.5"><ListVideo className="size-6 text-glow" />Playlists</h1>
        {gate('PLAYLIST') === 'allow' && (
          <form className="flex w-full gap-2 sm:w-auto" onSubmit={create}>
            <input className="input sm:w-64" aria-label="New playlist name" placeholder="New playlist name" value={name} onChange={(event) => setName(event.target.value)} maxLength={100} required />
            <button className="btn btn-primary shrink-0" disabled={busy || !name.trim()}><Plus className="size-4" />Create</button>
          </form>
        )}
      </div>
      {problem && <div className="mb-4"><ErrorMessage error={problem} /></div>}
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data?.length === 0 && <EmptyState icon={ListVideo} title="No playlists yet">{gate('PLAYLIST') === 'allow' ? 'Make one here, or press Playlist under a video.' : 'Playlists cannot be made right now.'}</EmptyState>}
      <div className="grid grid-cols-[repeat(auto-fill,minmax(15rem,1fr))] gap-5">
        {data?.map((playlist) => (
          <Link key={playlist.id} to={`/playlists/${playlist.id}`} className="group">
            <span className="relative grid aspect-video place-items-center overflow-clip rounded-xl bg-surface2 text-muted shadow-card">
              {playlist.thumbnailUrl
                ? <img src={playlist.thumbnailUrl} alt="" className="size-full object-cover transition duration-300 group-hover:scale-[1.03]" />
                : <ListVideo className="size-8" />}
              <span className="absolute bottom-2 right-2 flex items-center gap-1.5 rounded-md bg-black/80 px-2 py-0.5 text-xs font-semibold text-white">
                <ListVideo className="size-3.5" />{formatCount(playlist.videoCount, 'video')}
              </span>
            </span>
            <strong className="mt-2 block truncate text-sm">{playlist.name}</strong>
            <span className="text-xs text-muted">Private · View full playlist</span>
          </Link>
        ))}
      </div>
    </>
  )
}
