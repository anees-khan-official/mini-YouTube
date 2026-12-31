import { ListVideo, LogOut, Moon, Settings, ShieldCheck, SquarePlay, Sun, UserRound } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import useApi from '../hooks/useApi.js'
import useClickOutside from '../hooks/useClickOutside.js'
import useTheme from '../hooks/useTheme.js'
import Avatar from './Avatar.jsx'

export default function AccountMenu() {
  const { user, logout } = useAuth()
  const [theme, setTheme] = useTheme()
  const [open, setOpen] = useState(false)
  const close = useCallback(() => setOpen(false), [])
  const ref = useClickOutside(open, close)
  const admin = user.role === 'ADMIN'
  // an account the admin gave powers to gets the panel too
  const powers = useApi(admin ? null : '/admin/powers').data ?? []

  return (
    <div ref={ref} className="relative">
      <button onClick={() => setOpen(!open)} aria-label="Account menu" aria-expanded={open} className="block rounded-full max-md:shadow-[0_0_14px_rgb(225_29_29/0.6)] max-md:ring-2 max-md:ring-accent">
        <Avatar name={user.name} src={user.avatarUrl} />
      </button>
      {open && (
        <div className="card glass-pop absolute right-0 top-12 z-40 w-56 p-2">
          <p className="truncate px-3 pt-2 text-sm font-semibold">{user.name}</p>
          {admin && <p className="truncate px-3 pb-2 text-xs text-muted">{user.email}</p>}
          {admin ? (
            <>
              <Link to="/admin" className="menu-item" onClick={close}><ShieldCheck className="size-4" />Dashboard</Link>
              <Link to="/admin/profile" className="menu-item" onClick={close}><UserRound className="size-4" />Admin profile</Link>
            </>
          ) : (
            <>
              <Link to={`/channel/${user.id}`} className="menu-item" onClick={close}><UserRound className="size-4" />My channel</Link>
              <Link to="/my-videos" className="menu-item" onClick={close}><SquarePlay className="size-4" />Your videos</Link>
              <Link to="/playlists" className="menu-item" onClick={close}><ListVideo className="size-4" />Playlists</Link>
              {powers.length > 0 && <Link to="/admin" className="menu-item" onClick={close}><ShieldCheck className="size-4" />Admin panel</Link>}
              <Link to="/settings" className="menu-item" onClick={close}><Settings className="size-4" />Settings</Link>
            </>
          )}
          <button className="menu-item" onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')}>
            {theme === 'dark' ? <Sun className="size-4" /> : <Moon className="size-4" />}
            {theme === 'dark' ? 'White theme' : 'Black theme'}
          </button>
          <button className="menu-item" onClick={() => { close(); logout() }}><LogOut className="size-4" />Logout</button>
        </div>
      )}
    </div>
  )
}
