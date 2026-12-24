import { useCallback, useEffect, useRef } from 'react'

const fresh = () => ({ view: null, seconds: 0, sent: 0, at: null })

/** Follows one play-through of a video: counts it as a view and reports how long it was watched. */
export default function useWatchReport() {
  const play = useRef(fresh())

  /** Sends how long this play has been watched; works even while the page is closing. */
  const report = useCallback(() => {
    const { view, seconds, sent } = play.current
    const whole = Math.round(seconds)
    if (!view || whole <= sent) return
    play.current.sent = whole
    view.then((target) => target && navigator.sendBeacon(
      target.url,
      new Blob([JSON.stringify({ seconds: whole, key: target.key })], { type: 'application/json' }),
    ))
  }, [])

  useEffect(() => {
    window.addEventListener('pagehide', report)
    return () => {
      window.removeEventListener('pagehide', report)
      report()
    }
  }, [report])

  /** onView counts the view and resolves to where the watched time goes. */
  const start = useCallback((onView) => {
    if (!play.current.view) play.current.view = onView()
  }, [])

  // Only time that really played: a jump (seek) is not added
  const progress = useCallback((now) => {
    const step = now - (play.current.at ?? now)
    if (step > 0 && step < 2) play.current.seconds += step
    play.current.at = now
  }, [])

  const jump = useCallback(() => { play.current.at = null }, [])

  /** The play is over; the next one counts again. */
  const finish = useCallback(() => {
    report()
    play.current = fresh()
  }, [report])

  return { start, progress, jump, report, finish }
}
