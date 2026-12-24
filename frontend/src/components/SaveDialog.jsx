import { Clock, Plus } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import api from '../api/client.js'
import useApi from '../hooks/useApi.js'
import { formatCount } from '../utils/format.js'
import ErrorMessage from './ErrorMessage.jsx'
import Loading from './Loading.jsx'
import Modal from './Modal.jsx'

const row = 'size-4 accent-accent'

/**
 * Puts a video into playlists or takes it out. watchLater ({ checked, onChange }) adds that list
 * on top, where there is no button of its own for it.
 */
export default function SaveDialog({ videoId, watchLater, onClose }) {
  const { data, error, loading, reload } = useApi('/me/playlists', { videoId })
  const [changed, setChanged] = useState({}) // playlist id -> in it or not
  const [name, setName] = useState('')
  const [busy, setBusy] = useState(false)
  const [problem, setProblem] = useState(null)

  async function toggle(id, on) {
    setProblem(null)
    setChanged((values) => ({ ...values, [id]: on }))
    try {
      await api[on ? 'put' : 'delete'](`/me/playlists/${id}/videos/${videoId}`)
    } catch (failure) {
      setChanged((values) => ({ ...values, [id]: !on }))
      setProblem(failure)
    }
  }

  async function create(event) {
    event.preventDefault()
    setBusy(true)
    setProblem(null)
    try {
      await api.post('/me/playlists', { name, videoId })
      setName('')
      reload()
    } catch (failure) {
      setProblem(failure)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal title="Save video" onClose={onClose}>
      <div className="flex flex-col gap-1">
        {watchLater && (
          <label className="menu-item">
            <input type="checkbox" className={row} checked={watchLater.checked} onChange={(event) => watchLater.onChange(event.target.checked)} />
            <Clock className="size-4" />Watch later
          </label>
        )}
        {loading && <Loading />}
        {error && <ErrorMessage error={error} onRetry={reload} />}
        {data?.map((playlist) => (
          <label key={playlist.id} className="menu-item">
            <input type="checkbox" className={row} checked={changed[playlist.id] ?? playlist.contains} onChange={(event) => toggle(playlist.id, event.target.checked)} />
            <span className="min-w-0 flex-1 truncate">{playlist.name}</span>
            <span className="text-xs text-muted">{formatCount(playlist.videoCount, 'video')}</span>
          </label>
        ))}
        {data?.length === 0 && <p className="px-3 py-2 text-sm text-muted">You have no playlists yet. Make your first one below.</p>}
      </div>
      {problem && <div className="mt-3"><ErrorMessage error={problem} /></div>}
      <form className="mt-3 flex gap-2 border-t border-line pt-3" onSubmit={create}>
        <input className="input" aria-label="New playlist name" placeholder="New playlist name" value={name} onChange={(event) => setName(event.target.value)} maxLength={100} required />
        <button className="btn btn-primary shrink-0" disabled={busy || !name.trim()}><Plus className="size-4" />Create</button>
      </form>
      <Link to="/playlists" className="mt-3 block text-center text-sm font-semibold text-glow" onClick={onClose}>See all playlists</Link>
    </Modal>
  )
}
