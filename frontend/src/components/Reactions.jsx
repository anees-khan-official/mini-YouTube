import { Clock, ThumbsUp } from 'lucide-react'
import useToggle from '../hooks/useToggle.js'

/** The Like and Watch later buttons under a video. */
export default function Reactions({ videoId }) {
  const { state, busy, switchTo } = useToggle(`/videos/${videoId}/reactions`)
  if (!state) return null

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
    </>
  )
}
