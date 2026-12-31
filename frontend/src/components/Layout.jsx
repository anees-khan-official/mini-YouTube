import { ArrowLeft, House, Lock, Menu, Plus, Search, ShieldCheck, UserRound, X, Zap } from 'lucide-react'
import { useState } from 'react'
import { Link, NavLink, Navigate, Outlet, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import useApi from '../hooks/useApi.js'
import { usePermissions } from '../permissions/usePermissions.js'
import EmptyState from './EmptyState.jsx'
import AccountMenu from './AccountMenu.jsx'
import Assistant from './Assistant.jsx'
import AdminNav from './AdminNav.jsx'
import AnnouncementBanner from './AnnouncementBanner.jsx'
import Avatar from './Avatar.jsx'
import ErrorBoundary from './ErrorBoundary.jsx'
import { CreateIcon, TvIcon } from './icons.jsx'
import Logo from './Logo.jsx'
import Notifications from './Notifications.jsx'
import OfflineBanner from './OfflineBanner.jsx'
import PullToRefresh from './PullToRefresh.jsx'
import Sidebar from './Sidebar.jsx'

const headerButton = 'grid size-10 shrink-0 place-items-center rounded-full transition hover:bg-surface2'

function SearchForm({ query, onSubmit, className = '', autoFocus = false }) {
  return (
    <form onSubmit={onSubmit} role="search" className={`flex h-11 min-w-0 overflow-hidden rounded-full border border-line bg-surface/60 focus-within:border-accent ${className}`}>
      <label className="flex min-w-0 flex-1 items-center gap-3 pl-4">
        <Search className="size-4.5 shrink-0" aria-hidden="true" />
        <input key={query} name="q" type="search" defaultValue={query} autoFocus={autoFocus} placeholder="Search videos, creators, or topics..." aria-label="Search videos or accounts" className="w-full min-w-0 bg-transparent pr-3 text-[13.5px] outline-none placeholder:text-muted" />
      </label>
      <button aria-label="Search" className="grid w-14 shrink-0 place-items-center border-l border-line bg-surface2/60 transition hover:brightness-125"><Search className="size-4.5" /></button>
    </form>
  )
}

/** Phones and tablets: Home, Shorts, a round upload button, Subscriptions and You. */
function BottomBar() {
  const { user } = useAuth()
  const { gate } = usePermissions()
  const item = ({ isActive }) => `relative flex flex-1 flex-col items-center gap-1 py-2.5 text-[11px] font-medium ${isActive ? 'text-glow after:absolute after:bottom-0 after:h-[3px] after:w-10 after:rounded-full after:bg-glow' : 'text-fg'}`

  return (
    <nav aria-label="Bottom" className="bottom-bar fixed inset-x-2 bottom-[calc(0.5rem+env(safe-area-inset-bottom))] z-30 mx-auto flex max-w-xl items-center rounded-[26px] border px-1 backdrop-blur-xl lg:hidden">
      <NavLink to="/" end className={item}>
        {({ isActive }) => <><House className={`size-6 ${isActive ? 'fill-current' : ''}`} />Home</>}
      </NavLink>
      <NavLink to="/shorts" className={item}><Zap className="size-6" />Shorts</NavLink>
      {gate('UPLOAD') !== 'hide' && (
        <span className="flex flex-1 justify-center">
          <Link to="/upload" aria-label="Upload" className="grid size-14 place-items-center rounded-full bg-linear-to-br from-[#ff3b30] to-accent2 text-white shadow-[0_0_20px_rgb(225_29_29/0.55)] light:shadow-[0_4px_14px_rgb(225_29_29/0.4)]"><Plus className="size-7" /></Link>
        </span>
      )}
      <NavLink to="/subscriptions" className={item}><TvIcon className="size-6" />Subscriptions</NavLink>
      <NavLink to="/you" className={item}>
        {user ? <Avatar name={user.name} src={user.avatarUrl} size="xs" /> : <UserRound className="size-6" />}You
      </NavLink>
    </nav>
  )
}

/** A guest account that an admin gave admin powers gets a way into the panel. */
function GuestPanelLink() {
  const { data } = useApi('/admin/powers')
  if (!data?.length) return null
  return <Link to="/admin" className="btn btn-ghost btn-sm ml-1 max-md:hidden"><ShieldCheck className="size-4" />Admin panel</Link>
}

export default function Layout() {
  const { user, member } = useAuth()
  const { can, gate } = usePermissions()
  const location = useLocation()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const [collapsed, setCollapsed] = useState(() => localStorage.getItem('sidebar') === 'collapsed')
  // both remember the page they were opened on, so moving to another page closes them
  const [drawerAt, setDrawerAt] = useState(null)
  const [searchAt, setSearchAt] = useState(null)
  const drawer = drawerAt === location.key
  const searching = searchAt === location.key

  const query = params.get('q') ?? ''
  // choosing a category keeps you on the home page
  const isHome = location.pathname === '/' && !params.get('q') && !params.get('page')
  const isWatch = location.pathname.startsWith('/watch/')
  // shorts fill the whole space between the header and the bottom bar
  const isShorts = /^\/shorts(\/|$)/.test(location.pathname)
  // inside the admin panel the menu is the panel's own
  const inAdmin = user?.role === 'ADMIN' && /^\/admin(\/|$)/.test(location.pathname)

  // "default" means this is the first page of the visit, so there is nothing to go back to
  const goBack = () => (location.key === 'default' ? navigate('/') : navigate(-1))

  function search(event) {
    event.preventDefault()
    const text = new FormData(event.target).get('q').trim()
    setSearchAt(null)
    navigate(text ? `/?q=${encodeURIComponent(text)}` : '/')
  }

  function toggleMenu() {
    // wide screens narrow the sidebar; elsewhere it slides in over the page
    if (!isWatch && window.matchMedia('(min-width: 64rem)').matches) {
      localStorage.setItem('sidebar', collapsed ? 'open' : 'collapsed')
      setCollapsed(!collapsed)
    } else {
      setDrawerAt(location.key)
    }
  }

  // an admin may switch watching off for guests: they then only see the pages to sign in and read about it
  const openPage = /^\/(login|register|forgot-password|help|install)(\/|$)/.test(location.pathname)
  const blocked = !openPage && !can('WATCH')
  const page = blocked
    ? member
      ? <EmptyState icon={Lock} title="Watching is switched off">An admin switched watching off for accounts right now. Please come back later.</EmptyState>
      : <EmptyState icon={Lock} title="Sign in to watch"><Link to="/login" className="text-glow">Login</Link> or <Link to="/register" className="text-glow">create an account</Link> to watch videos.</EmptyState>
    : <Outlet key={location.key} />

  // an admin has the admin panel only: no home page, videos, search or uploads
  if (user?.role === 'ADMIN') {
    if (!inAdmin) return <Navigate to="/admin" replace />
    return (
      <>
        <header className="glass-bar sticky top-0 z-30 flex h-16 items-center gap-3 px-3 md:h-18 md:px-5">
          <Link to="/admin" aria-label="Admin dashboard" className="shrink-0"><Logo /></Link>
          <span className="flex-1" />
          <span className="flex items-center gap-1.5 rounded-full bg-accent/15 px-3 py-1 text-xs font-bold tracking-wide text-glow"><ShieldCheck className="size-3.5" />ADMIN</span>
          <AccountMenu />
        </header>
        <OfflineBanner />
        <div className="flex">
          <aside className="sticky top-18 hidden h-[calc(100dvh-4.5rem)] w-64 shrink-0 overflow-y-auto border-r border-line bg-surface/30 px-3 pb-6 pt-3 lg:block [scrollbar-width:none]">
            <AdminNav />
          </aside>
          <main className="min-w-0 flex-1 px-3 pb-24 pt-3 sm:px-5">
            <PullToRefresh>
              <ErrorBoundary key={location.pathname}>
                <div className="page-in"><Outlet /></div>
              </ErrorBoundary>
            </PullToRefresh>
          </main>
        </div>
      </>
    )
  }

  return (
    <>
      <header className="glass-bar sticky top-0 z-30 flex h-16 items-center gap-1 px-3 md:h-18 md:gap-3 md:px-5">
        {searching ? (
          <>
            <button className={headerButton} onClick={() => setSearchAt(null)} aria-label="Close search"><ArrowLeft className="size-5.5" /></button>
            <SearchForm query={query} onSubmit={search} autoFocus className="flex-1" />
          </>
        ) : (
          <>
            <button className={`${headerButton} max-md:hidden`} onClick={toggleMenu} aria-label="Menu"><Menu className="size-6" /></button>
            {!isHome && (
              <button className={headerButton} onClick={goBack} aria-label="Go back"><ArrowLeft className="size-5.5" /></button>
            )}
            <Link to="/" aria-label="Vistora home" className="shrink-0 md:mr-3"><Logo /></Link>

            <div className="flex flex-1 justify-center px-2 max-md:hidden">
              <SearchForm query={query} onSubmit={search} className="w-full max-w-168" />
            </div>
            <span className="flex-1 md:hidden" />

            <button className={`${headerButton} md:hidden`} onClick={() => setSearchAt(location.key)} aria-label="Search"><Search className="size-6" /></button>
            {gate('UPLOAD') !== 'hide' && (
              <Link to="/upload" className={`${headerButton} max-md:hidden`} aria-label="Upload video" title="Upload video"><CreateIcon className="size-6" /></Link>
            )}
            <span className="max-md:hidden"><Notifications /></span>
            {member ? <AccountMenu /> : (
              <>
                {user && <GuestPanelLink />}
                <Link to="/login" className="btn btn-primary ml-1 px-4 max-md:hidden">Login</Link>
                <Link to="/login" aria-label="Login" className="ml-1 grid size-9 shrink-0 place-items-center rounded-full border-2 border-accent bg-surface2 md:hidden"><UserRound className="size-4.5" /></Link>
              </>
            )}
          </>
        )}
      </header>
      <AnnouncementBanner />
      <OfflineBanner />

      {drawer && (
        <div className="fixed inset-0 z-50" data-no-pull onKeyDown={(event) => event.key === 'Escape' && setDrawerAt(null)}>
          <button className="absolute inset-0 size-full bg-black/60" onClick={() => setDrawerAt(null)} aria-label="Close menu" />
          <div className="drawer-in absolute inset-y-0 left-0 w-64 overflow-y-auto overscroll-contain border-r border-line bg-bg/80 p-3 shadow-2xl backdrop-blur-2xl">
            <div className="mb-3 flex items-center justify-between">
              <Logo />
              <button autoFocus className={headerButton} onClick={() => setDrawerAt(null)} aria-label="Close"><X className="size-5" /></button>
            </div>
            <Sidebar onNavigate={() => setDrawerAt(null)} />
          </div>
        </div>
      )}

      <div className="flex">
        {!isWatch && (
          <aside className={`sticky top-18 hidden h-[calc(100dvh-4.5rem)] shrink-0 overflow-y-auto border-r border-line bg-surface/30 pb-6 pt-3 lg:block ${collapsed ? 'w-20 px-1.5' : 'w-52 px-3'} [scrollbar-width:none]`}>
            <Sidebar collapsed={collapsed} />
          </aside>
        )}
        {isShorts ? (
          <main className="min-w-0 flex-1">
            <ErrorBoundary key={location.key}>
              {/* a new key on every visit starts the feed again, also from a short to "Shorts" */}
              {page}
            </ErrorBoundary>
          </main>
        ) : (
          <main className="min-w-0 flex-1 px-3 pb-40 sm:px-5 lg:pb-24">
            <PullToRefresh>
              <div className="pt-3">
                <ErrorBoundary key={location.pathname}>
                  <div className="page-in">
                    {blocked ? page : <Outlet />}
                  </div>
                </ErrorBoundary>
              </div>
            </PullToRefresh>
          </main>
        )}
      </div>

      <BottomBar />
      <Assistant key={user?.id ?? 'guest'} hidden={isShorts} />
    </>
  )
}
