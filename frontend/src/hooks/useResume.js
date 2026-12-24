import { useCallback, useEffect, useState } from 'react'
import api, { TOKEN_KEY } from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'

const GUEST_KEY = 'positions' // guests keep their places in this browser
const KEPT = 100

function guestPositions() {
  try {
    return JSON.parse(localStorage.getItem(GUEST_KEY)) ?? {}
  } catch {
    return {}
  }
}

/** The same rules as the server: the start and the last moments are not kept. */
function saveForGuest(videoId, seconds, duration) {
  const places = guestPositions()
  delete places[videoId]
  if (seconds >= 5 && !(duration && seconds >= duration - Math.max(5, duration / 20))) places[videoId] = seconds
  // the oldest entries go first
  const entries = Object.entries(places).slice(-KEPT)
  try {
    localStorage.setItem(GUEST_KEY, JSON.stringify(Object.fromEntries(entries)))
  } catch {
    // private browsing: the place is not remembered
  }
}

/**
 * Where to go on in a video. resumeAt is null until known; save keeps the new place, with the
 * account when signed in.
 */
export default function useResume(videoId) {
  const { user, loading } = useAuth()
  const userId = user?.id
  const [answer, setAnswer] = useState({})

  useEffect(() => {
    if (!userId || videoId == null) return undefined
    let cancelled = false
    api.get(`/me/positions/${videoId}`)
      .then(({ data }) => data.seconds)
      .catch(() => 0) // the video then simply starts at the beginning
      .then((seconds) => !cancelled && setAnswer({ videoId, seconds }))
    return () => { cancelled = true }
  }, [userId, videoId])

  let resumeAt = null
  if (!loading && videoId != null) {
    if (!userId) resumeAt = guestPositions()[videoId] ?? 0
    else if (answer.videoId === videoId) resumeAt = answer.seconds
  }

  const save = useCallback((seconds, duration) => {
    const whole = Math.floor(seconds)
    if (!userId) {
      saveForGuest(videoId, whole, duration)
      return
    }
    // keepalive: it still arrives when the page is being closed
    fetch(`/api/me/positions/${videoId}`, {
      method: 'PUT',
      keepalive: true,
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${localStorage.getItem(TOKEN_KEY)}` },
      body: JSON.stringify({ seconds: whole }),
    }).catch(() => {})
  }, [userId, videoId])

  return { resumeAt, save }
}
