import { Bookmark, Flag, MessageCircle, Play, Share2, ThumbsUp, Volume1, Volume2, VolumeX } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import api from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import useClickOutside from '../hooks/useClickOutside.js'
import useOnline from '../hooks/useOnline.js'
import useToggle from '../hooks/useToggle.js'
import useWatchReport from '../hooks/useWatchReport.js'
import { usePermissions } from '../permissions/usePermissions.js'
import { formatViews } from '../utils/format.js'
import { getPreferences } from '../utils/preferences.js'
import Avatar from './Avatar.jsx'
import Comments from './Comments.jsx'
import Modal from './Modal.jsx'
import ReportDialog from './ReportDialog.jsx'
import SaveDialog from './SaveDialog.jsx'
import SubscribeButton from './SubscribeButton.jsx'
import Verified from './Verified.jsx'

/**
 * Whether the browser lets a page set the loudness of a video. Computers and Android do; an iPhone
 * keeps it at the full volume and leaves the loudness to its volume buttons, so there the sound
 * button can only switch the sound on and off.
 */
const volumeSettable = (() => {
  if (typeof document === 'undefined') return true
  const probe = document.createElement('video')
  probe.volume = 0.5
  return probe.volume === 0.5
})()

function Action({ label, text, onClick, children, ...rest }) {
  return (
    <button onClick={onClick} aria-label={label} title={label} className="flex w-14 flex-col items-center gap-1 text-[11px] font-semibold disabled:opacity-60" {...rest}>
      <span className="on-media grid size-11 place-items-center rounded-full border border-white/20 bg-black/45 text-white backdrop-blur-md transition hover:bg-accent">{children}</span>
      <span className="max-w-full truncate max-md:drop-shadow-[0_1px_2px_black] max-md:text-white">{text}</span>
    </button>
  )
}

/** The buttons beside a short: like, comments, save, share, report and sound. */
function Actions({ video, muted, volume, onVolume, onToggleSound }) {
  const { state, busy, switchTo } = useToggle(`/videos/${video.id}/reactions`)
  const [volumeOpen, setVolumeOpen] = useState(false)
  const closeVolume = useCallback(() => setVolumeOpen(false), [])
  const volumeBox = useClickOutside(volumeOpen, closeVolume)
  const level = muted ? 0 : volume
  const SoundIcon = level === 0 ? VolumeX : level < 0.5 ? Volume1 : Volume2
  const [copied, setCopied] = useState(false)
  const { user } = useAuth()
  const { gate } = usePermissions()
  const location = useLocation()
  const navigate = useNavigate()
  const [dialog, setDialog] = useState(null) // 'comments', 'save' or 'report'
  const [comments, setComments] = useState(null) // the count after the panel was opened
  const count = comments ?? state?.comments ?? 0
  const close = () => setDialog(null)

  // saving and reporting need an account (and what the server allows it); reading comments does not
  function open(name, needs) {
    if (!user || gate(needs) === 'login') navigate('/login', { state: { from: location.pathname } })
    else setDialog(name)
  }

  async function share() {
    const url = `${window.location.origin}/shorts/${video.id}`
    try {
      if (navigator.share) await navigator.share({ title: video.title, url })
      else {
        await navigator.clipboard.writeText(url)
        setCopied(true)
        setTimeout(() => setCopied(false), 2000)
      }
    } catch {
      // closing the share sheet is not an error
    }
  }

  return (
    <div className="flex flex-col items-center gap-2 max-md:absolute max-md:bottom-5 max-md:right-1 md:self-end md:pb-2">
      {gate('LIKE') !== 'hide' && (
        <Action label={state?.liked ? 'Unlike' : 'Like'} aria-pressed={state?.liked ?? false} disabled={!state || busy} text={state?.likes > 0 ? state.likes : 'Like'} onClick={() => switchTo(`/videos/${video.id}/like`, !state.liked, 'LIKE')}>
          <ThumbsUp className={`size-5 ${state?.liked ? 'fill-current text-glow' : ''}`} />
        </Action>
      )}
      <Action label="Comments" text={count > 0 ? count : 'Comment'} onClick={() => setDialog('comments')}>
        <MessageCircle className="size-5" />
      </Action>
      {/* without playlists, saving is only Watch later */}
      <Action label="Save" text={state?.saved ? 'Saved' : 'Save'} disabled={!state} onClick={() => (gate('PLAYLIST') === 'hide' ? switchTo(`/videos/${video.id}/watch-later`, !state.saved) : open('save', 'PLAYLIST'))}>
        <Bookmark className={`size-5 ${state?.saved ? 'fill-current text-glow' : ''}`} />
      </Action>
      <Action label="Share" text={copied ? 'Copied' : 'Share'} onClick={share}><Share2 className="size-5" /></Action>
      {user?.id !== video.uploaderId && gate('REPORT') !== 'hide' && <Action label="Report" text="Report" onClick={() => open('report', 'REPORT')}><Flag className="size-5" /></Action>}
      {!volumeSettable ? (
        <Action label={muted ? 'Unmute' : 'Mute'} text={muted ? 'Muted' : 'Sound'} onClick={onToggleSound}>
          {muted ? <VolumeX className="size-5" /> : <Volume2 className="size-5" />}
        </Action>
      ) : (
      /* the button opens a volume bar: the sound is set by hand, not only switched off */
      <div ref={volumeBox} className="relative">
        <Action label="Volume" text={level === 0 ? 'Muted' : `${Math.round(level * 100)}%`} aria-expanded={volumeOpen} onClick={() => setVolumeOpen(!volumeOpen)}>
          <SoundIcon className="size-5" />
        </Action>
        {volumeOpen && (
          <div className="on-media absolute right-full top-1 z-10 mr-2 flex items-center gap-2 rounded-full border border-white/15 bg-neutral-900/80 py-1 pl-1 pr-3.5 text-white backdrop-blur-xl">
            <button onClick={onToggleSound} aria-label={level === 0 ? 'Unmute' : 'Mute'} className="grid size-9 shrink-0 place-items-center rounded-full hover:bg-white/15">
              <SoundIcon className="size-5" />
            </button>
            <input
              type="range" aria-label="Volume" min={0} max={1} step={0.05} value={level}
              onChange={(event) => onVolume(Number(event.target.value))}
              style={{ background: `linear-gradient(to right, var(--player) ${level * 100}%, rgb(255 255 255 / .25) ${level * 100}%)` }}
              className="range w-28 touch-none"
            />
          </div>
        )}
      </div>
      )}
      {dialog === 'comments' && (
        <Modal title="Comments" side onClose={close}>
          <Comments videoId={video.id} onCount={setComments} heading={false} />
        </Modal>
      )}
      {dialog === 'save' && (
        <SaveDialog videoId={video.id} onClose={close} watchLater={{ checked: state.saved, onChange: (on) => switchTo(`/videos/${video.id}/watch-later`, on) }} />
      )}
      {dialog === 'report' && <ReportDialog videoId={video.id} onClose={close} />}
    </div>
  )
}

/**
 * One full-screen short. Only the one on screen plays; its neighbours (near) are loaded so that
 * the next swipe starts at once.
 */
export default function ShortSlide({ video, active, near, muted, volume, paused, onTogglePlay, onToggleSound, onVolume, onBlocked }) {
  const element = useRef(null)
  const bar = useRef(null)
  const { start, progress, jump, report, finish } = useWatchReport()
  // a list does not give the addresses of the video, only the single video does
  const [source, setSource] = useState(video.streamUrl ? video : null)
  const [failed, setFailed] = useState(false)
  // no picture yet, or it ran out of data: a spinner shows until it plays again
  const [waiting, setWaiting] = useState(true)
  const [attempt, setAttempt] = useState(0) // a new number loads the video again
  const resume = useRef(0) // where to go on from after loading it again
  const misses = useRef(0) // failed downloads in a row
  const broken = useRef(false) // the download broke off and is not going on by itself
  const online = useOnline()

  const recover = useCallback(() => {
    resume.current = element.current?.currentTime || resume.current
    setFailed(false)
    setWaiting(true)
    setAttempt((n) => n + 1)
  }, [])

  // the connection is back: go on from where it stopped, like YouTube does. A short that is
  // playing from what it has already loaded is left alone.
  useEffect(() => {
    if (!near) return undefined
    const back = () => {
      const media = element.current
      if (broken.current || !media || media.readyState < HTMLMediaElement.HAVE_FUTURE_DATA || media.error) {
        misses.current = 0
        recover()
      }
    }
    window.addEventListener('online', back)
    return () => window.removeEventListener('online', back)
  }, [near, recover])

  useEffect(() => {
    if (!near || source) return undefined
    let cancelled = false
    api.get(`/videos/${video.id}`)
      .then(({ data }) => !cancelled && setSource(data))
      // without a connection it is tried again when it is back, not given up
      .catch(() => !cancelled && navigator.onLine && setFailed(true))
    return () => { cancelled = true }
  }, [near, source, video.id, attempt])

  const play = useCallback(() => {
    const media = element.current
    if (!media || !active || paused) return
    media.play().catch((error) => {
      // browsers allow sound only after a tap or a key: start silently and offer the sound
      if (error.name !== 'NotAllowedError') return
      media.muted = true
      onBlocked()
      media.play().catch(() => {})
    })
  }, [active, paused, onBlocked])

  // the video is attached only while it is on screen or next to it
  useEffect(() => {
    if (!near || !source) return undefined
    const media = element.current
    let hls
    let cancelled = false
    const startAt = resume.current
    resume.current = 0
    broken.current = false
    // a plain address: go on from where the video stopped once it knows its length
    const attach = (address) => {
      media.src = address
      if (startAt > 0) media.addEventListener('loadedmetadata', () => { media.currentTime = startAt }, { once: true })
    }
    if (source.hlsUrl) {
      import('hls.js').then(({ default: Hls }) => {
        if (cancelled) return
        if (!Hls.isSupported()) {
          attach(source.hlsUrl) // Safari on iPhone plays HLS itself
          return
        }
        hls = new Hls({ startPosition: startAt > 0 ? startAt : -1 })
        if (getPreferences().dataSaver) hls.on(Hls.Events.MANIFEST_PARSED, () => { hls.autoLevelCapping = 0 })
        let retries = 0
        hls.on(Hls.Events.FRAG_LOADED, () => { retries = 0; broken.current = false })
        hls.on(Hls.Events.ERROR, (event, data) => {
          if (!data.fatal) return
          // no connection: wait and try again (at once when the connection comes back), do not give up
          if (data.type === Hls.ErrorTypes.NETWORK_ERROR && retries++ < 5) {
            setWaiting(true)
            broken.current = true
            if (navigator.onLine) setTimeout(() => !cancelled && hls.startLoad(), 1500)
            return
          }
          if (data.type === Hls.ErrorTypes.MEDIA_ERROR && retries++ < 2) {
            hls.recoverMediaError()
            return
          }
          // the original file is the fallback when the converted one cannot be played
          hls.destroy()
          attach(source.streamUrl)
        })
        hls.loadSource(source.hlsUrl)
        hls.attachMedia(media)
      }).catch(() => attach(source.streamUrl))
    } else {
      attach(source.streamUrl)
    }
    return () => {
      cancelled = true
      hls?.destroy()
      media.removeAttribute('src')
      media.load()
    }
  }, [near, source, attempt])

  useEffect(() => {
    const media = element.current
    if (!media) return
    media.muted = muted
    media.volume = volumeSettable ? volume : 1
  }, [muted, volume, near])

  useEffect(() => {
    if (active && !paused) play()
    else element.current?.pause()
  }, [active, paused, play, near])

  // leaving a short ends that play; coming back counts as a new one
  useEffect(() => {
    if (!active) return undefined
    const media = element.current
    return () => {
      finish()
      if (media) media.currentTime = 0
    }
  }, [active, finish])

  const countView = () => api.post(`/videos/${video.id}/views`)
    .then(({ data }) => (data.viewId ? { url: `/api/videos/${video.id}/views/${data.viewId}`, key: data.key } : null))
    .catch(() => null) // a missed count must not disturb playback

  return (
    <article aria-label={video.title} data-active={active} className="relative flex h-full snap-start snap-always items-center justify-center md:gap-3 md:py-3">
      <div className="on-media relative size-full overflow-clip bg-black text-white md:w-auto md:aspect-9/16 md:rounded-2xl md:shadow-card">
        {video.thumbnailUrl && <img src={video.thumbnailUrl} alt="" aria-hidden="true" loading="lazy" className="absolute inset-0 size-full scale-110 object-cover blur-2xl brightness-[.4]" />}
        {near ? (
          <video
            ref={element}
            className="relative size-full object-contain"
            poster={video.thumbnailUrl ?? undefined}
            preload="auto"
            loop
            playsInline
            onLoadStart={() => setWaiting(true)}
            onWaiting={() => setWaiting(true)}
            onCanPlay={() => { setFailed(false); setWaiting(false); play() }}
            onError={(event) => {
              const media = event.target
              if (!media.getAttribute('src') || media.src.startsWith('blob:')) return
              // The download broke off. Without a connection wait for it (the listener above goes on
              // when it is back); with one, try again a few times before saying it cannot be played.
              broken.current = true
              if (!navigator.onLine) {
                setWaiting(true)
              } else if (misses.current++ < 3) {
                setWaiting(true)
                setTimeout(recover, 1000 * misses.current)
              } else {
                setFailed(true)
              }
            }}
            onPlaying={() => { misses.current = 0; setWaiting(false); if (active) start(countView) }}
            onPause={report}
            onSeeking={jump}
            onTimeUpdate={(event) => {
              const { currentTime, duration } = event.target
              progress(currentTime)
              if (duration) bar.current.style.width = `${(currentTime / duration) * 100}%`
            }}
          />
        ) : (
          video.thumbnailUrl && <img src={video.thumbnailUrl} alt="" loading="lazy" className="relative size-full object-contain" />
        )}
        <button onClick={onTogglePlay} aria-label={paused ? 'Play video' : 'Pause video'} tabIndex={active ? 0 : -1} className="absolute inset-0 grid size-full place-items-center">
          {active && paused && <span className="grid size-16 place-items-center rounded-full bg-black/55 backdrop-blur"><Play className="size-7 fill-current" /></span>}
        </button>

        {active && !paused && !failed && waiting && (
          <div role="status" className="pointer-events-none absolute inset-0 grid place-items-center">
            <div className="flex flex-col items-center gap-2">
              <span className="size-12 animate-spin rounded-full border-4 border-white/30 border-t-white" />
              <span className="sr-only">Loading</span>
              {!online && <span aria-hidden="true" className="rounded-full bg-black/60 px-3 py-1 text-xs font-semibold">No connection. It goes on when it is back.</span>}
            </div>
          </div>
        )}

        {failed && <p role="alert" className="pointer-events-none absolute inset-x-6 top-1/3 rounded-xl bg-black/70 px-4 py-3 text-center text-sm">This short could not be played. Swipe to the next one.</p>}

        <div className="pointer-events-none absolute inset-x-0 bottom-0 bg-linear-to-t from-black/85 via-black/45 to-transparent px-3 pb-4 pt-16 max-md:pr-18">
          <div className="pointer-events-auto flex flex-wrap items-center gap-2.5">
            <Link to={`/channel/${video.uploaderId}`} className="flex min-w-0 items-center gap-2">
              <Avatar name={video.uploaderName} src={video.uploaderAvatarUrl} size="sm" />
              <strong className="truncate text-sm">{video.uploaderName}</strong>
              <Verified show={video.uploaderVerified} />
            </Link>
            {near && <SubscribeButton channelId={video.uploaderId} />}
          </div>
          <p className="mt-2 line-clamp-2 text-sm font-semibold wrap-anywhere">{video.title}</p>
          <p className="mt-0.5 text-xs text-white/70">{formatViews(video.views)}</p>
        </div>
        <div aria-hidden="true" className="absolute inset-x-0 bottom-0 h-0.5 bg-white/25"><div ref={bar} className="h-full w-0 bg-glow" /></div>
      </div>
      {near && <Actions video={video} muted={muted} volume={volume} onVolume={onVolume} onToggleSound={onToggleSound} />}
    </article>
  )
}
