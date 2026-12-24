import { Check, LoaderCircle, Maximize, Minimize, Pause, Play, Settings, TriangleAlert, Volume1, Volume2, VolumeX } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import useClickOutside from '../hooks/useClickOutside.js'
import useWatchReport from '../hooks/useWatchReport.js'
import { formatDuration } from '../utils/format.js'
import { getPreferences, setPreference } from '../utils/preferences.js'

const SPEEDS = [0.5, 0.75, 1, 1.25, 1.5, 2]
const control = 'grid size-9 shrink-0 place-items-center rounded-lg transition hover:bg-white/15'

/** How far the seek bar is played (accent) and downloaded (light). */
const fill = (played, loaded) =>
  `linear-gradient(to right, var(--player) ${played}%, rgb(255 255 255 / .45) ${played}% ${loaded}%, rgb(255 255 255 / .22) ${loaded}%)`

/**
 * Plays the HLS renditions when they exist, otherwise the original file. In both cases the
 * video is fetched in pieces, so playback starts before the whole file has arrived.
 */
export default function VideoPlayer({ src, hlsUrl, poster, title, onRetry, onView, resumeAt = 0, onPosition, autoStart = false, endScreen }) {
  const box = useRef(null)
  const element = useRef(null)
  const player = useRef(null)
  const watch = useWatchReport()
  const hideTimer = useRef(null)
  const [preferences] = useState(getPreferences) // as they were when the video opened

  const [failed, setFailed] = useState(false)
  const [playing, setPlaying] = useState(false)
  const [waiting, setWaiting] = useState(false)
  const [time, setTime] = useState(0)
  const [duration, setDuration] = useState(0)
  const [buffered, setBuffered] = useState(0)
  const [volume, setVolume] = useState(1)
  const [muted, setMuted] = useState(false)
  const [speed, setSpeed] = useState(preferences.speed)
  const [fullscreen, setFullscreen] = useState(false)
  const [active, setActive] = useState(true)
  const [menu, setMenu] = useState(false)
  const [qualities, setQualities] = useState([]) // [{ level, name }]
  const [chosen, setChosen] = useState(-1) // -1 lets the player decide
  const [current, setCurrent] = useState(-1)
  const [ended, setEnded] = useState(false)
  const [startAt] = useState(resumeAt) // only as the video opened
  const [resumed, setResumed] = useState(false) // the note about going on where it stopped
  const resumedTimer = useRef(null)
  const place = useRef({ time: 0, saved: 0, duration: 0, played: false })

  /** Keeps where the video is, once it has really played. */
  const keep = useCallback(() => {
    const { time: now, duration: length, played } = place.current
    if (!played) return
    place.current.saved = now
    onPosition?.(now, length)
  }, [onPosition])

  const keepOnLeave = useRef(keep)
  useEffect(() => {
    keepOnLeave.current = keep
  })
  useEffect(() => {
    const leave = () => keepOnLeave.current()
    window.addEventListener('pagehide', leave)
    return () => {
      window.removeEventListener('pagehide', leave)
      clearTimeout(resumedTimer.current)
      leave()
    }
  }, [])

  function goOn(video) {
    if (!(startAt > 0 && startAt < video.duration - 5)) return
    video.currentTime = startAt
    setResumed(true)
    clearTimeout(resumedTimer.current)
    resumedTimer.current = setTimeout(() => setResumed(false), 8000)
  }

  const closeMenu = useCallback(() => setMenu(false), [])
  const menuRef = useClickOutside(menu, closeMenu)
  const [volumeOpen, setVolumeOpen] = useState(false) // the volume slider of narrow screens
  const closeVolume = useCallback(() => setVolumeOpen(false), [])
  const volumeRef = useClickOutside(volumeOpen, closeVolume)

  useEffect(() => {
    if (!hlsUrl || failed) return undefined
    let hls
    let cancelled = false
    let retries = 0
    const reconnect = () => hls?.startLoad()
    import('hls.js').then(({ default: Hls }) => {
      if (cancelled) return
      if (!Hls.isSupported()) {
        element.current.src = hlsUrl // Safari on iPhone plays HLS itself
        return
      }
      hls = new Hls({ startPosition: startAt > 0 ? startAt : -1 })
      player.current = hls
      hls.on(Hls.Events.MANIFEST_PARSED, () => {
        if (preferences.dataSaver) hls.autoLevelCapping = 0 // the first level is the lowest
        // Named after the shorter side, so portrait videos read 360p too
        setQualities(hls.levels.map((level, index) => ({ level: index, name: `${Math.min(level.width, level.height)}p` })))
      })
      hls.on(Hls.Events.LEVEL_SWITCHED, (event, data) => setCurrent(data.level))
      hls.on(Hls.Events.FRAG_BUFFERED, () => { retries = 0 })
      hls.on(Hls.Events.ERROR, (event, data) => {
        if (!data.fatal) return
        const canRecover = !data.details.startsWith('manifest') && retries++ < 3
        if (canRecover && data.type === Hls.ErrorTypes.NETWORK_ERROR) hls.startLoad()
        else if (canRecover && data.type === Hls.ErrorTypes.MEDIA_ERROR) hls.recoverMediaError()
        else setFailed(true)
      })
      hls.loadSource(hlsUrl)
      hls.attachMedia(element.current)
      window.addEventListener('online', reconnect)
    }).catch(() => setFailed(true))
    return () => {
      cancelled = true
      window.removeEventListener('online', reconnect)
      hls?.destroy()
      player.current = null
      setQualities([])
      setChosen(-1)
      setCurrent(-1)
    }
  }, [hlsUrl, failed, preferences, startAt])

  // the browser goes back to the default rate whenever a source is attached
  useEffect(() => {
    element.current.defaultPlaybackRate = preferences.speed
    element.current.playbackRate = preferences.speed
  }, [preferences])

  // the sound stays as it was left on the last video
  useEffect(() => {
    if (!element.current) return
    const { volume: saved, muted: silent } = getPreferences()
    element.current.volume = saved
    element.current.muted = silent
  }, [failed])

  function handleVolumeChange(event) {
    const { volume: level, muted: silent } = event.target
    setVolume(level)
    setMuted(silent)
    setPreference('volume', level)
    setPreference('muted', silent)
  }

  function handleTime(event) {
    const now = event.target.currentTime
    watch.progress(now)
    setTime(now)
    place.current.time = now
    if (Math.abs(now - place.current.saved) >= 5) keep()
  }

  useEffect(() => {
    const change = () => setFullscreen(document.fullscreenElement === box.current)
    document.addEventListener('fullscreenchange', change)
    return () => {
      document.removeEventListener('fullscreenchange', change)
      clearTimeout(hideTimer.current)
    }
  }, [])

  /** Shows the controls and hides them again after a moment without input. */
  function wake() {
    setActive(true)
    clearTimeout(hideTimer.current)
    hideTimer.current = setTimeout(() => {
      setActive(false)
      setVolumeOpen(false)
    }, 2500)
  }

  const showControls = active || !playing || menu

  function togglePlay() {
    const video = element.current
    if (video.paused) video.play().catch(() => {})
    else video.pause()
  }

  function seek(seconds) {
    const video = element.current
    video.currentTime = Math.min(Math.max(seconds, 0), video.duration || 0)
    setTime(video.currentTime)
  }

  function changeVolume(value) {
    const video = element.current
    video.volume = Math.min(Math.max(value, 0), 1)
    video.muted = video.volume === 0
  }

  function toggleMute() {
    const video = element.current
    video.muted = !video.muted
    // unmuting a slider that was dragged to nothing must be heard
    if (!video.muted && video.volume === 0) video.volume = 0.5
  }

  function toggleFullscreen() {
    if (document.fullscreenElement) document.exitFullscreen()
    else if (box.current.requestFullscreen) box.current.requestFullscreen()
    else element.current.webkitEnterFullscreen?.() // iPhone
  }

  function chooseQuality(level) {
    setChosen(level)
    if (player.current) player.current.currentLevel = level // switches at once
    setMenu(false)
  }

  function chooseSpeed(rate) {
    element.current.playbackRate = rate
    setMenu(false)
  }

  function onKeyDown(event) {
    if (event.target.closest('input') || (event.key === ' ' && event.target.closest('button'))) return
    const actions = {
      ' ': togglePlay,
      k: togglePlay,
      f: toggleFullscreen,
      m: toggleMute,
      ArrowLeft: () => seek(element.current.currentTime - 5),
      ArrowRight: () => seek(element.current.currentTime + 5),
      ArrowUp: () => changeVolume(element.current.volume + 0.1),
      ArrowDown: () => changeVolume(element.current.volume - 0.1),
    }
    if (!actions[event.key]) return
    event.preventDefault()
    actions[event.key]()
    wake()
  }

  // One view per play-through: pausing does not add more, watching again after the end does
  function handlePlaying() {
    setWaiting(false)
    place.current.played = true
    watch.start(onView)
  }

  if (failed) {
    return (
      <div role="alert" className="on-media flex aspect-video flex-col items-center justify-center gap-4 rounded-2xl bg-black p-4 text-center text-white">
        <TriangleAlert className="size-9 text-amber-400" />
        <p>This video could not be played. Check your connection.</p>
        <button className="btn btn-primary" onClick={() => { setFailed(false); onRetry() }}>Try again</button>
      </div>
    )
  }

  const level = muted ? 0 : volume
  const SoundIcon = level === 0 ? VolumeX : level < 0.5 ? Volume1 : Volume2
  const slider = {
    type: 'range', 'aria-label': 'Volume', min: 0, max: 1, step: 0.05, value: level,
    onChange: (e) => { changeVolume(Number(e.target.value)); wake() },
    style: { background: fill(level * 100, 0) },
  }
  const percent = (value) => (duration ? Math.min((value / duration) * 100, 100) : 0)
  const currentName = qualities.find((q) => q.level === current)?.name
  const chosenName = chosen === -1 ? `Auto${currentName ? ` · ${currentName}` : ''}` : qualities[chosen]?.name
  const option = 'flex w-full items-center justify-between gap-6 rounded-lg px-3 py-1.5 text-left hover:bg-white/10 max-sm:py-0.5 max-sm:text-xs'

  return (
    <div
      ref={box}
      data-no-pull
      tabIndex={0}
      role="region"
      aria-label={`Video player: ${title}`}
      onKeyDown={onKeyDown}
      onPointerMove={wake}
      className={`on-media relative overflow-clip bg-black text-white ${fullscreen ? 'size-full' : 'aspect-video max-h-[72vh] w-full rounded-2xl shadow-card'} ${showControls ? '' : 'cursor-none'}`}
    >
      {poster && <img src={poster} alt="" aria-hidden="true" className="absolute inset-0 size-full scale-110 object-cover blur-2xl brightness-[.4]" />}
      <video
        ref={element}
        className="relative size-full object-contain"
        src={hlsUrl ? undefined : src}
        poster={poster ?? undefined}
        preload="metadata"
        autoPlay={preferences.autoplay || autoStart}
        playsInline
        onClick={() => { if (!showControls) wake(); else togglePlay() }}
        onPlay={() => { setPlaying(true); setEnded(false); wake() }}
        onPause={() => { setPlaying(false); watch.report(); keep() }}
        onPlaying={handlePlaying}
        onWaiting={() => setWaiting(true)}
        onCanPlay={() => setWaiting(false)}
        onEnded={() => { watch.finish(); setEnded(true) }}
        onLoadedMetadata={(e) => goOn(e.target)}
        onSeeking={watch.jump}
        onTimeUpdate={handleTime}
        onDurationChange={(e) => {
          const length = Number.isFinite(e.target.duration) ? e.target.duration : 0
          place.current.duration = length
          setDuration(length)
        }}
        onProgress={(e) => { const ranges = e.target.buffered; if (ranges.length) setBuffered(ranges.end(ranges.length - 1)) }}
        onVolumeChange={handleVolumeChange}
        onRateChange={(e) => setSpeed(e.target.playbackRate)}
        onError={() => { if (!hlsUrl) setFailed(true) }}
      />

      {waiting && playing && <LoaderCircle className="pointer-events-none absolute inset-0 m-auto size-12 animate-spin" aria-label="Buffering" />}
      {!playing && (
        <button onClick={togglePlay} aria-label="Play video" className="absolute inset-0 m-auto grid size-16 place-items-center rounded-full border border-white/30 bg-black/40 backdrop-blur-md transition hover:scale-105 hover:bg-accent">
          <Play className="size-7 fill-current" />
        </button>
      )}

      {resumed && (
        <div role="status" className="absolute left-2 top-2 flex items-center gap-2 rounded-full border border-white/20 bg-black/50 py-1 pl-3 pr-1 text-xs backdrop-blur-md sm:left-4 sm:top-4">
          Continued at {formatDuration(startAt)}
          <button className="rounded-full bg-white/15 px-2.5 py-1 font-semibold hover:bg-white/25" onClick={() => { seek(0); setResumed(false); onPosition?.(0, duration) }}>Start over</button>
        </div>
      )}

      <div className={`pointer-events-none absolute inset-0 flex flex-col justify-end transition-opacity ${showControls ? 'opacity-100' : 'opacity-0'}`}>
        <div className={`bg-linear-to-t from-black/90 to-transparent px-2 pb-2 pt-10 sm:px-4 ${showControls ? 'pointer-events-auto' : ''}`}>
          <input
            type="range" aria-label="Seek" className="range block w-full" min={0} max={duration || 0} step="any" value={time}
            aria-valuetext={`${formatDuration(time)} of ${formatDuration(duration)}`}
            onChange={(e) => seek(Number(e.target.value))}
            style={{ background: fill(percent(time), percent(buffered)) }}
          />
          <div className="mt-1.5 flex items-center gap-1 text-[13px] sm:gap-2">
            <button className={control} onClick={togglePlay} aria-label={playing ? 'Pause' : 'Play'}>
              {playing ? <Pause className="size-5 fill-current" /> : <Play className="size-5 fill-current" />}
            </button>
            <button className={`${control} max-sm:hidden`} onClick={toggleMute} aria-label={muted ? 'Unmute' : 'Mute'}>
              <SoundIcon className="size-5" />
            </button>
            <input {...slider} className="range w-20 max-sm:hidden" />
            {/* no room for a slider in the row on phones: the speaker opens one above it */}
            <div ref={volumeRef} className="sm:hidden">
              <button className={control} onClick={() => setVolumeOpen(!volumeOpen)} aria-expanded={volumeOpen} aria-label="Volume control">
                <SoundIcon className="size-5" />
              </button>
              {volumeOpen && (
                <div className="absolute bottom-13 left-2 flex items-center gap-2.5 rounded-full border border-white/10 bg-neutral-900/70 backdrop-blur-xl py-1 pl-1 pr-4">
                  <button className={control} onClick={toggleMute} aria-label={muted ? 'Unmute' : 'Mute'}>
                    <SoundIcon className="size-5" />
                  </button>
                  <input {...slider} className="range w-36 touch-none" />
                  <span aria-hidden="true" className="w-9 text-right text-xs tabular-nums">{Math.round(level * 100)}%</span>
                </div>
              )}
            </div>
            <span className="whitespace-nowrap tabular-nums">{formatDuration(time)} / {formatDuration(duration)}</span>
            <span className="flex-1" />

            <div ref={menuRef}>
              <button onClick={() => setMenu(!menu)} aria-haspopup="menu" aria-expanded={menu} aria-label="Settings" className="flex h-9 items-center gap-1.5 rounded-lg bg-white/15 px-2.5 font-semibold hover:bg-white/25">
                <Settings className="size-4" />
                {qualities.length > 0 && <span>{chosenName}</span>}
                {speed !== 1 && <span>{speed}x</span>}
              </button>
              {menu && (
                <div
                  role="menu"
                  // on phones it covers the player; a tap on its empty area closes it
                  onClick={(e) => e.target === e.currentTarget && setMenu(false)}
                  className="absolute bottom-14 right-4 flex max-h-[calc(100%-4.5rem)] gap-1 overflow-auto rounded-xl border border-white/10 bg-neutral-900/70 backdrop-blur-xl p-1.5 max-sm:inset-2 max-sm:max-h-none max-sm:justify-center"
                >
                  {qualities.length > 0 && (
                    <div className="w-36">
                      <p className="px-3 py-1 text-[11px] font-bold uppercase tracking-wider text-neutral-400">Quality</p>
                      {[{ level: -1, name: 'Auto' }, ...[...qualities].reverse()].map(({ level, name }) => (
                        <button key={level} role="menuitemradio" aria-checked={chosen === level} className={option} onClick={() => chooseQuality(level)}>
                          {name}{chosen === level && <Check className="size-3.5" />}
                        </button>
                      ))}
                    </div>
                  )}
                  <div className="w-28">
                    <p className="px-3 py-1 text-[11px] font-bold uppercase tracking-wider text-neutral-400">Speed</p>
                    {SPEEDS.map((rate) => (
                      <button key={rate} role="menuitemradio" aria-checked={speed === rate} className={option} onClick={() => chooseSpeed(rate)}>
                        {rate}x{speed === rate && <Check className="size-3.5" />}
                      </button>
                    ))}
                  </div>
                </div>
              )}
            </div>
            <button className={control} onClick={toggleFullscreen} aria-label={fullscreen ? 'Exit full screen' : 'Full screen'}>
              {fullscreen ? <Minimize className="size-5" /> : <Maximize className="size-5" />}
            </button>
          </div>
        </div>
      </div>
      {ended && endScreen?.(() => setEnded(false))}
    </div>
  )
}
