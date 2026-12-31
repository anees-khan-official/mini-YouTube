import { Clock, EllipsisVertical, ListPlus, Share2, UserRound } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import api from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import useClickOutside from '../hooks/useClickOutside.js'
import { usePermissions } from '../permissions/usePermissions.js'
import SaveDialog from './SaveDialog.jsx'

/** The three dots beside a video: watch later, playlist, share and the channel. */
export default function CardMenu({ video, className = '' }) {
  const { user } = useAuth()
  const { gate } = usePermissions()
  const location = useLocation()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const [done, setDone] = useState({}) // what each action answered
  const close = useCallback(() => {
    setOpen(false)
    setDone({})
  }, [])
  const ref = useClickOutside(open, close)
  const [saving, setSaving] = useState(false) // the playlist box, which outlives the menu

  function playlist() {
    if (!user || gate('PLAYLIST') === 'login') {
      navigate('/login', { state: { from: location.pathname } })
      return
    }
    close()
    setSaving(true)
  }

  async function watchLater() {
    if (!user) {
      navigate('/login', { state: { from: location.pathname } })
      return
    }
    try {
      await api.put(`/videos/${video.id}/watch-later`)
      setDone({ later: 'Saved to Watch later' })
    } catch {
      setDone({ later: 'Could not save, try again' })
    }
  }

  async function share() {
    const url = `${window.location.origin}/watch/${video.id}`
    try {
      if (navigator.share) {
        await navigator.share({ title: video.title, url })
        close()
      } else {
        await navigator.clipboard.writeText(url)
        setDone({ share: 'Link copied' })
      }
    } catch (error) {
      if (error.name !== 'AbortError') setDone({ share: 'Could not share' }) // AbortError: closed by the user
    }
  }

  return (
    <div ref={ref} className={`relative shrink-0 self-start ${className}`}>
      <button onClick={() => (open ? close() : setOpen(true))} aria-label={`More actions for ${video.title}`} aria-expanded={open} className="-mr-1.5 grid size-8 place-items-center rounded-full">
        <EllipsisVertical className="size-4.5" />
      </button>
      {open && (
        // opens upwards so the bottom bar never covers it
        <div className="card glass-pop absolute bottom-9 right-0 z-20 w-56 p-2">
          <button className="menu-item" onClick={watchLater}><Clock className="size-4" />{done.later ?? 'Save to Watch later'}</button>
          {gate('PLAYLIST') !== 'hide' && <button className="menu-item" onClick={playlist}><ListPlus className="size-4" />Save to playlist</button>}
          <button className="menu-item" onClick={share}><Share2 className="size-4" />{done.share ?? 'Share'}</button>
          <Link to={`/channel/${video.uploaderId}`} className="menu-item" onClick={close}><UserRound className="size-4" />Go to channel</Link>
        </div>
      )}
      {saving && <SaveDialog videoId={video.id} onClose={() => setSaving(false)} />}
    </div>
  )
}
