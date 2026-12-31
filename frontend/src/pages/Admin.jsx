import { ChevronDown, ShieldCheck } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link, Navigate, useParams } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import EmptyState from '../components/EmptyState.jsx'
import Loading from '../components/Loading.jsx'
import useApi from '../hooks/useApi.js'
import useClickOutside from '../hooks/useClickOutside.js'
import { ActiveUsers, AllUsers, BlockedUsers, Roles } from './admin/UserPages.jsx'
import { Analytics, ReportsSummary, Trending, VideoViews } from './admin/AnalyticsPages.jsx'
import { Categories, Comments, Playlists, Videos } from './admin/ContentPages.jsx'
import Dashboard from './admin/Dashboard.jsx'
import ReportedContent from './admin/Reports.jsx'
import { ADMIN_GROUPS, adminPath, sectionsFor } from './admin/sections.js'
import { AssistantAdmin, Faq, Messages, Tickets } from './admin/SupportPages.jsx'
import { AdminProfile, Announcements, Logs, Notifications, Website } from './admin/SystemPages.jsx'

const PAGES = {
  dashboard: Dashboard,
  videos: Videos,
  categories: Categories,
  comments: Comments,
  playlists: Playlists,
  reported: ReportedContent,
  users: AllUsers,
  'active-users': ActiveUsers,
  'blocked-users': BlockedUsers,
  analytics: Analytics,
  'video-views': VideoViews,
  trending: Trending,
  reports: ReportsSummary,
  tickets: Tickets,
  faq: Faq,
  assistant: AssistantAdmin,
  messages: Messages,
  notifications: Notifications,
  announcements: Announcements,
  website: Website,
  roles: Roles,
  logs: Logs,
  profile: AdminProfile,
}

/** On small screens the menu is a button that opens the list of all pages. */
function SectionPicker({ section, allowed, standalone }) {
  const [open, setOpen] = useState(false)
  const close = useCallback(() => setOpen(false), [])
  const ref = useClickOutside(open, close)
  const current = allowed.find(({ id }) => id === section)
  const Icon = current?.icon ?? ShieldCheck

  return (
    <div ref={ref} className={`relative mb-4 ${standalone ? '' : 'lg:hidden'}`}>
      <button onClick={() => setOpen(!open)} aria-expanded={open} aria-haspopup="listbox" className="card flex h-12 w-full items-center gap-3 px-4 text-left text-sm font-semibold">
        <Icon className="size-5 shrink-0 text-glow" /><span className="flex-1 truncate">{current?.label}</span><ChevronDown className={`size-4 transition ${open ? 'rotate-180' : ''}`} />
      </button>
      {open && (
        <div className="card glass-pop absolute inset-x-0 top-14 z-30 max-h-[60dvh] overflow-y-auto p-2" data-no-pull>
          {ADMIN_GROUPS.filter((group) => group.sections.some((item) => allowed.includes(item))).map((group) => (
            <div key={group.title} className="mb-1">
              <h2 className="px-3 pb-1 pt-2 text-[11px] font-bold uppercase tracking-wider text-muted">{group.title}</h2>
              {group.sections.filter((item) => allowed.includes(item)).map(({ id, label, icon: ItemIcon }) => (
                <Link key={id} to={adminPath(id)} onClick={close} aria-current={id === section ? 'page' : undefined} className={`menu-item ${id === section ? 'bg-surface2 font-semibold text-glow' : ''}`}>
                  <ItemIcon className="size-4" />{label}
                </Link>
              ))}
            </div>
          ))}
        </div>
      )}
    </div>
  )
}

/** The admin panel; the menu is in the sidebar (AdminNav), and on small screens a list on top. The server checks the role on every request. */
export default function Admin() {
  const { user } = useAuth()
  const { section = 'dashboard' } = useParams()
  const { data: powers, loading } = useApi('/admin/powers')

  if (loading) return <Loading />
  const allowed = sectionsFor(powers ?? [])
  if (allowed.length === 0) {
    return <div className="mx-auto max-w-220"><EmptyState icon={ShieldCheck} title="Only for admins" /></div>
  }
  const Page = allowed.some(({ id }) => id === section) ? PAGES[section] : null
  // not allowed here, or no such page: the first page this account may use
  if (!Page) return <Navigate to={adminPath(allowed[0].id)} replace />
  return (
    <div className="mx-auto max-w-220">
      <SectionPicker section={section} allowed={allowed} standalone={user.role !== 'ADMIN'} />
      <Page key={section} />
    </div>
  )
}
