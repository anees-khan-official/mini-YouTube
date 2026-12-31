import { LogOut } from 'lucide-react'
import { Link, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import useApi from '../hooks/useApi.js'
import { ADMIN_GROUPS, adminPath } from '../pages/admin/sections.js'

/** The menu of the admin panel, in place of the main menu while an admin is inside the panel. */
export default function AdminNav({ onNavigate }) {
  const { pathname } = useLocation()
  const { logout } = useAuth()
  // the pages whose power an admin switched off for admins are not in the menu
  const powers = useApi('/admin/powers').data
  const current = pathname.replace(/^\/admin\/?/, '').split('/')[0] || 'dashboard'

  return (
    <nav aria-label="Admin" className="flex flex-col gap-0.5">
      {ADMIN_GROUPS.map((group) => ({ ...group, sections: group.sections.filter((item) => !powers || powers.includes(item.power)) })).filter((group) => group.sections.length > 0).map((group) => (
        <div key={group.title} className="mt-2 flex flex-col gap-0.5 border-t border-line pt-2.5 first:mt-0 first:border-0 first:pt-0">
          <h2 className="px-3.5 pb-1 text-[11px] font-bold uppercase tracking-wider text-muted">{group.title}</h2>
          {group.sections.map(({ id, label, icon: Icon }) => {
            const active = id === current
            return (
              <Link key={id} to={adminPath(id)} onClick={onNavigate} aria-current={active ? 'page' : undefined}
                className={`flex h-10 shrink-0 items-center gap-3.5 rounded-xl px-3.5 text-[13px] ${active ? 'nav-active font-semibold' : 'font-medium text-fg transition hover:bg-surface2/70 hover:ring-1 hover:ring-inset hover:ring-(--glass-line)'}`}>
                <Icon className="size-4.5 shrink-0" />{label}
              </Link>
            )
          })}
        </div>
      ))}
      <button onClick={() => { onNavigate?.(); logout() }} className="mt-3 flex h-10.5 shrink-0 items-center gap-3.5 rounded-xl border border-(--glass-line) bg-surface2/70 px-3.5 text-[13px] font-medium transition hover:brightness-125">
        <LogOut className="size-4.5 shrink-0" />Logout
      </button>
    </nav>
  )
}
