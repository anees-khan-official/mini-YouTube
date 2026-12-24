import { Link, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import { LINK_GROUPS, MAIN_LINKS, isCurrent, linksFor } from './navigation.js'

/** collapsed shows the main links as a narrow rail with the names under the icons. */
export default function Sidebar({ collapsed = false, onNavigate }) {
  const location = useLocation()
  const { user } = useAuth()

  function item({ to, label, icon: Icon }) {
    const active = isCurrent(to, location)
    const look = active
      ? 'bg-linear-to-r from-[#5a14e6] to-[#3d0aa8]/80 text-white light:from-[#262626] light:to-black shadow-lg shadow-accent/25 ring-1 ring-inset ring-white/15'
      : 'text-fg transition hover:bg-surface2/70 hover:ring-1 hover:ring-inset hover:ring-(--glass-line)'
    return (
      <Link
        key={to}
        to={to}
        onClick={onNavigate}
        aria-current={active ? 'page' : undefined}
        className={collapsed
          ? `flex flex-col items-center gap-1 rounded-xl px-1 py-3 text-[10px] ${look}`
          : `flex h-10.5 shrink-0 items-center gap-5 rounded-xl px-3.5 text-[13.5px] ${active ? 'font-semibold' : 'font-medium'} ${look}`}
      >
        <Icon className={`size-5 shrink-0 ${active && label === 'Home' ? 'fill-current' : ''}`} />
        {label}
      </Link>
    )
  }

  if (collapsed) {
    return <nav aria-label="Main" className="flex flex-col gap-1">{MAIN_LINKS.map(item)}</nav>
  }
  return (
    <nav aria-label="Main" className="flex flex-col gap-0.5">
      {MAIN_LINKS.map(item)}
      {LINK_GROUPS.map((group) => (
        <div key={group.title} className="mt-3 flex flex-col gap-0.5 border-t border-line pt-3">
          <h2 className="px-3.5 pb-1.5 text-sm font-bold">{group.title}</h2>
          {linksFor(group, user).map(item)}
        </div>
      ))}
    </nav>
  )
}
