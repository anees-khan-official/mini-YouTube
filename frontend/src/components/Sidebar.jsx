import { LogOut } from 'lucide-react'
import { Link, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import { usePermissions } from '../permissions/usePermissions.js'
import { LINK_GROUPS, isCurrent, linksFor, mainLinksFor } from './navigation.js'

/** collapsed shows the main links as a narrow rail with the names under the icons. */
export default function Sidebar({ collapsed = false, onNavigate }) {
  const location = useLocation()
  const { user, member, logout } = useAuth()
  const { gate } = usePermissions()

  function item({ to, label, icon: Icon }) {
    const active = isCurrent(to, location)
    const look = active
      ? 'nav-active'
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
    return <nav aria-label="Main" className="flex flex-col gap-1">{mainLinksFor(user).map(item)}</nav>
  }
  return (
    <nav aria-label="Main" className="flex flex-col gap-0.5">
      {mainLinksFor(user).map(item)}
      {LINK_GROUPS.map((group) => (
        <div key={group.title} className="mt-3 flex flex-col gap-0.5 border-t border-line pt-3">
          <h2 className="px-3.5 pb-1.5 text-sm font-semibold text-muted">{group.title}</h2>
          {linksFor(group, user, gate).map(item)}
        </div>
      ))}
      {member && (
        <button onClick={() => { onNavigate?.(); logout() }} className="mt-3 flex h-10.5 shrink-0 items-center gap-5 rounded-xl border border-(--glass-line) bg-surface2/70 px-3.5 text-[13.5px] font-medium transition hover:brightness-125">
          <LogOut className="size-5 shrink-0" />Logout
        </button>
      )}
    </nav>
  )
}
