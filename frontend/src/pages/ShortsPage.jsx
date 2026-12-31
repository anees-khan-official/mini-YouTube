import { ChevronDown, ChevronUp, Volume2 } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { useParams, useSearchParams } from 'react-router-dom'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Loading from '../components/Loading.jsx'
import ShortSlide from '../components/ShortSlide.jsx'
import useShortsFeed from '../hooks/useShortsFeed.js'
import { readCategory } from '../utils/categories.js'
import { getPreferences, setPreference } from '../utils/preferences.js'

const arrow = 'grid size-11 place-items-center rounded-full bg-surface2 transition hover:bg-accent hover:text-white disabled:opacity-40'

/** Shorts one after another: swipe up (or scroll, or the arrow keys) for the next one. */
export default function ShortsPage() {
  const { id } = useParams()
  const [startId] = useState(id) // the address follows the scrolling; the start does not
  const [params] = useSearchParams()
  const category = readCategory(params)
  const [active, setActive] = useState(0)
  const [muted, setMuted] = useState(() => getPreferences().muted)
  // Shorts have their own volume, which starts at the full volume of the computer
  const [volume, setVolume] = useState(() => getPreferences().shortsVolume)
  const [blocked, setBlocked] = useState(false) // the browser refused sound without a tap
  const [paused, setPaused] = useState(false)
  const scroller = useRef(null)
  const { items, error, empty, retry } = useShortsFeed(startId, category, active)
  const current = items[active]?.video

  // so that refreshing, sharing and coming back open the same short
  useEffect(() => {
    if (current) window.history.replaceState(window.history.state, '', `/shorts/${current.id}${window.location.search}`)
  }, [current])

  // the volume is the viewer's own choice (0 to 1) and is kept for the next short and visit
  const changeVolume = useCallback((value) => {
    setVolume(value)
    setPreference('shortsVolume', value)
    if (value > 0) {
      setBlocked(false)
      setMuted(false)
      setPreference('muted', false)
    }
  }, [])

  const go = useCallback((step) => {
    const box = scroller.current
    box?.scrollBy({ top: step * box.clientHeight, behavior: 'smooth' })
  }, [])

  const toggleSound = useCallback(() => {
    const next = !(muted || blocked)
    setBlocked(false)
    setMuted(next)
    setPreference('muted', next)
    // sound on after the volume was dragged to zero would still be silent
    if (!next && volume === 0) changeVolume(0.5)
  }, [muted, blocked, volume, changeVolume])

  const onBlocked = useCallback(() => setBlocked(true), [])

  useEffect(() => {
    function onKey(event) {
      if (event.target.closest?.('input, textarea, select, [role="dialog"]')) return
      if (document.querySelector('[aria-modal="true"]')) return // comments and other boxes over the page
      if (event.key === ' ' && event.target.closest?.('button, a')) return
      const actions = {
        ArrowDown: () => go(1),
        ArrowUp: () => go(-1),
        ' ': () => setPaused((value) => !value),
        k: () => setPaused((value) => !value),
        m: toggleSound,
      }
      if (!actions[event.key]) return
      event.preventDefault()
      actions[event.key]()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [go, toggleSound])

  function onScroll(event) {
    const index = Math.round(event.target.scrollTop / event.target.clientHeight)
    if (index !== active) {
      setActive(index)
      setPaused(false)
    }
  }

  const height = 'h-[calc(100dvh-4rem-var(--bottom-bar))] md:h-[calc(100dvh-4.5rem-var(--bottom-bar))]'

  if (empty) return <div className="p-4"><EmptyState title="No shorts yet">Videos under one minute appear here.</EmptyState></div>
  if (items.length === 0) return <div className="p-4">{error ? <ErrorMessage error={error} onRetry={retry} /> : <Loading />}</div>

  return (
    <div className={`relative ${height}`}>
      <h1 className="sr-only">Shorts</h1>
      <div ref={scroller} onScroll={onScroll} data-no-pull className="h-full snap-y snap-mandatory overflow-y-auto overscroll-contain [scrollbar-width:none]">
        {items.map(({ key, video }, index) => (
          <ShortSlide
            key={key}
            video={video}
            active={index === active}
            near={Math.abs(index - active) <= 1}
            muted={muted || blocked}
            volume={volume}
            paused={index === active && paused}
            onTogglePlay={() => setPaused((value) => !value)}
            onToggleSound={toggleSound}
            onVolume={changeVolume}
            onBlocked={onBlocked}
          />
        ))}
      </div>
      {blocked && !muted && (
        <button onClick={toggleSound} className="btn btn-primary absolute left-1/2 top-3 -translate-x-1/2"><Volume2 className="size-4" />Tap for sound</button>
      )}
      <div className="absolute right-4 top-1/2 flex -translate-y-1/2 flex-col gap-3 max-md:hidden">
        <button className={arrow} onClick={() => go(-1)} disabled={active === 0} aria-label="Previous short"><ChevronUp className="size-5" /></button>
        <button className={arrow} onClick={() => go(1)} disabled={active >= items.length - 1} aria-label="Next short"><ChevronDown className="size-5" /></button>
      </div>
    </div>
  )
}
