import { Megaphone, X } from 'lucide-react'
import { useState } from 'react'
import useApi from '../hooks/useApi.js'

const KEY = 'announcements-closed'
const closedBefore = () => {
  try {
    return JSON.parse(sessionStorage.getItem(KEY)) ?? []
  } catch {
    return []
  }
}

/** The announcements an admin posted, on top of every page. Closing one hides it until the tab is closed. */
export default function AnnouncementBanner() {
  const { data } = useApi('/announcements')
  const [closed, setClosed] = useState(closedBefore)
  const shown = (data?.announcements ?? []).filter((item) => !closed.includes(item.id))
  if (shown.length === 0) return null

  function close(id) {
    const next = [...closed, id]
    sessionStorage.setItem(KEY, JSON.stringify(next))
    setClosed(next)
  }

  return (
    <div className="flex flex-col">
      {shown.map((item) => (
        <p key={item.id} role="status" className="flex items-start gap-3 bg-linear-to-r from-accent2 to-accent px-4 py-2.5 text-sm text-white">
          <Megaphone className="mt-0.5 size-4 shrink-0" />
          <span className="min-w-0 flex-1 wrap-anywhere"><strong>{item.title}</strong> {item.message}</span>
          <button onClick={() => close(item.id)} aria-label="Close announcement" className="shrink-0 rounded-full p-0.5 hover:bg-white/20"><X className="size-4" /></button>
        </p>
      ))}
    </div>
  )
}
