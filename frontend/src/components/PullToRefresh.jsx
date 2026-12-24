import { RefreshCw } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useRefresh } from '../refresh/useRefresh.js'

const TOUCH_DISTANCE = 70 // half of the finger's travel
const WHEEL_DISTANCE = 250 // about three notches of a mouse wheel

/** At the top of a page, pull down with a finger (or keep scrolling up with the wheel) to refresh. */
export default function PullToRefresh({ children }) {
  const { refresh } = useRefresh()
  const [pull, setPull] = useState(0)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    let startY = null
    let distance = 0
    let wheeled = 0
    let lastWheel = 0
    let lastBelowTop = 0
    let running = false

    const atTop = () => window.scrollY <= 0
    const ignored = (target) => target.closest?.('textarea, input, select, [data-no-pull]')

    async function run() {
      if (running) return
      running = true
      setBusy(true)
      setPull(0)
      await refresh()
      setBusy(false)
      running = false
      lastBelowTop = Date.now()
    }

    function touchStart(event) {
      startY = atTop() && event.touches.length === 1 && !ignored(event.target) ? event.touches[0].clientY : null
      distance = 0
    }
    function touchMove(event) {
      if (startY === null) return
      distance = atTop() ? Math.max(event.touches[0].clientY - startY, 0) / 2 : 0
      setPull(Math.min(distance, TOUCH_DISTANCE))
    }
    function touchEnd() {
      if (startY !== null && distance >= TOUCH_DISTANCE) run()
      else setPull(0)
      startY = null
    }
    function scroll() {
      if (!atTop()) lastBelowTop = Date.now()
    }
    function wheel(event) {
      const now = Date.now()
      // the momentum that brought the page to the top must not count
      if (!atTop() || event.deltaY >= 0 || now - lastBelowTop < 600 || ignored(event.target)) {
        wheeled = 0
        return
      }
      if (now - lastWheel > 400) wheeled = 0
      lastWheel = now
      wheeled -= event.deltaY
      if (wheeled >= WHEEL_DISTANCE) {
        wheeled = 0
        run()
      }
    }

    const listeners = { touchstart: touchStart, touchmove: touchMove, touchend: touchEnd, touchcancel: touchEnd, scroll, wheel }
    Object.entries(listeners).forEach(([name, handler]) => window.addEventListener(name, handler, { passive: true }))
    return () => Object.entries(listeners).forEach(([name, handler]) => window.removeEventListener(name, handler))
  }, [refresh])

  const height = busy ? 64 : pull
  return (
    <>
      <div
        className="flex flex-col items-center justify-end gap-1.5 overflow-hidden text-xs text-muted transition-[height] duration-150"
        style={{ height }}
        role="status"
      >
        {height > 0 && (
          <>
            <span className="grid size-9 shrink-0 place-items-center rounded-full bg-surface2 text-glow">
              <RefreshCw className={`size-4.5 ${busy ? 'animate-spin' : ''}`} style={busy ? undefined : { transform: `rotate(${pull * 4}deg)` }} />
            </span>
            <span className="pb-1">{busy ? 'Refreshing…' : pull >= TOUCH_DISTANCE ? 'Release to refresh' : 'Pull to refresh'}</span>
          </>
        )}
      </div>
      {children}
    </>
  )
}
