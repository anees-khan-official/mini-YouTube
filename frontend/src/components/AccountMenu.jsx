import { ListVideo, LogOut, Moon, Settings, ShieldCheck, SquarePlay, Sun, UserRound } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import useClickOutside from '../hooks/useClickOutside.js'
import useTheme from '../hooks/useTheme.js'
import Avatar from './Avatar.jsx'

export default function AccountMenu() {
  const { user, logout } = useAuth()
  const [theme, setTheme] = useTheme()
  const [open, setOpen] = useState(false)
  const close = useCallback(() => setOpen(false), [])
  const ref = useClickOutside(open, close)

  return (
    <div ref={ref} className="relative">
      <button onClick={() => setOpen(!open)} aria-label="Account menu" aria-expanded={open} className="block rounded-full max-md:shadow-[0_0_14px_rgb(155_43_255/0.75)] max-md:ring-2 max-md:ring-[#9b2bff] max-md:light:shadow-none max-md:light:ring-accent">
        <Avatar name={user.name} src={user.avatarUrl} />
      </button>
      {open && (
        <div className="card glass-pop absolute right-0 top-12 z-40 w-56 p-2">
          <p className="truncate px-3 py-2 text-sm font-semibold">{user.name}</p>
          <Link to={`/channel/${user.id}`} className="menu-item" onClick={close}><UserRound className="size-4" />My channel</Link>
          <Link to="/my-videos" className="menu-item" onClick={close}><SquarePlay className="size-4" />Your videos</Link>
          <Link to="/playlists" className="menu-item" onClick={close}><ListVideo className="size-4" />Playlists</Link>
          {user.role === 'ADMIN' && <Link to="/admin" className="menu-item" onClick={close}><ShieldCheck className="size-4" />Admin panel</Link>}
          <Link to="/settings" className="menu-item" onClick={close}><Settings className="size-4" />Settings</Link>
          <button className="menu-item" onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')}>
            {theme === 'dark' ? <Sun className="size-4" /> : <Moon className="size-4" />}
            {theme === 'dark' ? 'Light theme' : 'Dark theme'}
          </button>
          <button className="menu-item" onClick={() => { close(); logout() }}><LogOut className="size-4" />Logout</button>
        </div>
      )}
    </div>
  )
}
