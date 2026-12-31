import { ChevronRight, LogOut } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import { usePermissions } from '../permissions/usePermissions.js'
import Avatar from '../components/Avatar.jsx'
import { ADMIN_LINK, LINK_GROUPS, linksFor } from '../components/navigation.js'

/** The menu on phones, where there is no sidebar. */
export default function You() {
  const { user, member, logout } = useAuth()
  const { gate } = usePermissions()

  return (
    <div className="mx-auto max-w-160">
      {member ? (
        <Link to={`/channel/${user.id}`} className="card flex items-center gap-3.5 p-4">
          <Avatar name={user.name} src={user.avatarUrl} size="md" />
          <span className="min-w-0 flex-1">
            <strong className="block truncate">{user.name}</strong>
            <span className="text-xs text-muted">View your channel</span>
          </span>
          <ChevronRight className="size-5 text-muted" />
        </Link>
      ) : (
        <div className="card flex items-center justify-between gap-3 p-4">
          <p className="text-sm text-muted">Sign in to keep your history, likes and subscriptions.</p>
          <Link to="/login" state={{ from: '/you' }} className="btn btn-primary">Login</Link>
        </div>
      )}

      {user?.role === 'ADMIN' && (
        <Link to={ADMIN_LINK.to} className="card mt-4 flex items-center gap-4 px-4 py-3.5 text-sm font-semibold">
          <ADMIN_LINK.icon className="size-5 text-glow" />{ADMIN_LINK.label}<ChevronRight className="ml-auto size-5 text-muted" />
        </Link>
      )}

      {LINK_GROUPS.map((group) => (
        <section key={group.title} className="mt-5">
          <h2 className="mb-1 px-1 text-sm font-bold">{group.title}</h2>
          {linksFor(group, user, gate).map(({ to, label, icon: Icon }) => (
            <Link key={to} to={to} className="flex items-center gap-4 rounded-xl px-2 py-3 text-sm hover:bg-surface2">
              <Icon className="size-5" />{label}
            </Link>
          ))}
        </section>
      ))}
      {member && (
        <button onClick={logout} className="mt-3 flex w-full items-center gap-4 rounded-xl border-t border-line px-2 py-3.5 text-left text-sm hover:bg-surface2">
          <LogOut className="size-5" />Logout
        </button>
      )}
    </div>
  )
}
