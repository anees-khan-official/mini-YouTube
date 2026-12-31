import { Bell, Megaphone } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import useApi from '../hooks/useApi.js'
import useClickOutside from '../hooks/useClickOutside.js'
import { formatAge } from '../utils/format.js'
import { usePreferences } from '../utils/preferences.js'
import Thumbnail from './Thumbnail.jsx'

const bell = 'relative grid size-10 shrink-0 place-items-center rounded-full transition hover:bg-surface2'

/** New videos from the channels this account is subscribed to. */
function Inbox({ userId }) {
  const storageKey = `notifications-seen:${userId}`
  const { data } = useApi('/me/subscriptions/videos', { size: 8 })
  const news = useApi('/announcements').data?.notifications ?? []
  const [seen, setSeen] = useState(() => Number(localStorage.getItem(storageKey)) || 0)
  const [open, setOpen] = useState(null) // while open, the time that counted as seen before
  const close = useCallback(() => setOpen(null), [])
  const ref = useClickOutside(open !== null, close)

  const { badge } = usePreferences()
  const items = data?.items ?? []
  const unread = badge ? [...items, ...news].filter((entry) => Date.parse(entry.createdAt) > seen).length : 0

  function toggle() {
    if (open !== null) return close()
    setOpen(seen)
    const now = Date.now()
    setSeen(now)
    localStorage.setItem(storageKey, now)
  }

  return (
    <div ref={ref} className="relative">
      <button onClick={toggle} className={bell} aria-label={unread ? `Notifications, ${unread} new` : 'Notifications'} aria-expanded={open !== null}>
        <Bell className="size-5.5" />
        {unread > 0 && <span className="absolute right-0.5 top-0.5 grid h-4 min-w-4 place-items-center rounded-full bg-red-600 px-1 text-[10px] font-bold text-white">{unread}</span>}
      </button>
      {open !== null && (
        <div className="card glass-pop absolute -right-12 top-12 z-40 max-h-[70dvh] w-[min(22rem,calc(100vw-1.5rem))] overflow-y-auto p-2">
          <h2 className="px-2 py-2 text-sm font-bold">Notifications</h2>
          {news.map((note) => (
            <div key={`n${note.id}`} className="flex gap-3 rounded-lg p-2">
              <span className="grid size-9 shrink-0 place-items-center rounded-full bg-accent/15 text-glow"><Megaphone className="size-4" /></span>
              <span className="min-w-0 flex-1 text-xs text-muted">
                <span className="block text-[13px] font-semibold leading-snug text-fg">{note.title}</span>
                <span className="block wrap-anywhere">{note.message}</span>
                <span className="block">{formatAge(note.createdAt)}</span>
              </span>
              {Date.parse(note.createdAt) > open && <span className="mt-1 size-2 shrink-0 rounded-full bg-glow" aria-label="New" />}
            </div>
          ))}
          {items.length === 0 && news.length === 0 && <p className="px-2 pb-3 text-sm text-muted">Subscribe to a channel to hear about its new videos.</p>}
          {items.map((video) => (
            <Link key={video.id} to={`/watch/${video.id}`} onClick={close} className="flex gap-3 rounded-lg p-2 hover:bg-surface2">
              <Thumbnail video={video} className="w-24 shrink-0 self-start" />
              <span className="min-w-0 flex-1 text-xs text-muted">
                <span className="line-clamp-2 text-[13px] font-medium leading-snug text-fg">{video.title}</span>
                <span className="block truncate">{video.uploaderName} · {formatAge(video.createdAt)}</span>
              </span>
              {Date.parse(video.createdAt) > open && <span className="mt-1 size-2 shrink-0 rounded-full bg-glow" aria-label="New" />}
            </Link>
          ))}
        </div>
      )}
    </div>
  )
}

export default function Notifications() {
  const { user } = useAuth()
  if (user) return <Inbox key={user.id} userId={user.id} />
  return <Link to="/subscriptions" className={bell} aria-label="Notifications"><Bell className="size-5.5" /></Link>
}
