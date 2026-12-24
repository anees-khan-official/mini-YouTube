import { Clock, Flag, ListPlus, ThumbsUp } from 'lucide-react'
import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import useToggle from '../hooks/useToggle.js'
import ReportDialog from './ReportDialog.jsx'
import SaveDialog from './SaveDialog.jsx'

/** The buttons under a video: like, watch later, playlist and report. */
export default function Reactions({ videoId, ownerId }) {
  const { state, busy, switchTo } = useToggle(`/videos/${videoId}/reactions`)
  const { user } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const [dialog, setDialog] = useState(null) // 'save' or 'report'
  if (!state) return null

  function open(name) {
    if (!user) navigate('/login', { state: { from: location.pathname } })
    else setDialog(name)
  }

  return (
    <>
      <button className="btn btn-ghost" onClick={() => switchTo(`/videos/${videoId}/like`, !state.liked)} aria-pressed={state.liked} aria-label={state.liked ? 'Unlike' : 'Like'} disabled={busy}>
        <ThumbsUp className={`size-4 ${state.liked ? 'fill-glow text-glow' : ''}`} />
        {state.likes > 0 ? state.likes : 'Like'}
      </button>
      <button className="btn btn-ghost" onClick={() => switchTo(`/videos/${videoId}/watch-later`, !state.saved)} aria-pressed={state.saved} disabled={busy}>
        <Clock className={`size-4 ${state.saved ? 'text-glow' : ''}`} />
        {state.saved ? 'Saved' : 'Watch later'}
      </button>
      <button className="btn btn-ghost" onClick={() => open('save')}><ListPlus className="size-4" />Playlist</button>
      {user?.id !== ownerId && (
        <button className="btn btn-ghost" onClick={() => open('report')}><Flag className="size-4" />Report</button>
      )}
      {dialog === 'save' && <SaveDialog videoId={videoId} onClose={() => setDialog(null)} />}
      {dialog === 'report' && <ReportDialog videoId={videoId} onClose={() => setDialog(null)} />}
    </>
  )
}
