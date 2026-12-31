import { Clock, Flag, ListPlus, ThumbsUp } from 'lucide-react'
import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import { usePermissions } from '../permissions/usePermissions.js'
import useToggle from '../hooks/useToggle.js'
import ReportDialog from './ReportDialog.jsx'
import SaveDialog from './SaveDialog.jsx'

/** The buttons under a video: like, watch later, playlist and report. */
export default function Reactions({ videoId, ownerId }) {
  const { state, busy, switchTo } = useToggle(`/videos/${videoId}/reactions`)
  const { user } = useAuth()
  const { gate } = usePermissions()
  const location = useLocation()
  const navigate = useNavigate()
  const [dialog, setDialog] = useState(null) // 'save' or 'report'
  if (!state) return null

  // a visitor, or a guest account that is refused, is taken to the login page; an account that is refused has no button
  function open(name, needs) {
    if (!user || gate(needs) === 'login') navigate('/login', { state: { from: location.pathname } })
    else setDialog(name)
  }

  return (
    <>
      {gate('LIKE') !== 'hide' ? (
        <button className="btn btn-ghost" onClick={() => switchTo(`/videos/${videoId}/like`, !state.liked, 'LIKE')} aria-pressed={state.liked} aria-label={state.liked ? 'Unlike' : 'Like'} disabled={busy}>
          <ThumbsUp className={`size-4 ${state.liked ? 'fill-glow text-glow' : ''}`} />
          {state.likes > 0 ? state.likes : 'Like'}
        </button>
      ) : state.likes > 0 && (
        // the count stays for everybody, the button is only for those who may like
        <span className="btn btn-ghost pointer-events-none"><ThumbsUp className="size-4" />{state.likes}</span>
      )}
      <button className="btn btn-ghost" onClick={() => switchTo(`/videos/${videoId}/watch-later`, !state.saved)} aria-pressed={state.saved} disabled={busy}>
        <Clock className={`size-4 ${state.saved ? 'text-glow' : ''}`} />
        {state.saved ? 'Saved' : 'Watch later'}
      </button>
      {gate('PLAYLIST') !== 'hide' && <button className="btn btn-ghost" onClick={() => open('save', 'PLAYLIST')}><ListPlus className="size-4" />Playlist</button>}
      {user?.id !== ownerId && gate('REPORT') !== 'hide' && (
        <button className="btn btn-ghost" onClick={() => open('report', 'REPORT')}><Flag className="size-4" />Report</button>
      )}
      {dialog === 'save' && <SaveDialog videoId={videoId} onClose={() => setDialog(null)} />}
      {dialog === 'report' && <ReportDialog videoId={videoId} onClose={() => setDialog(null)} />}
    </>
  )
}
