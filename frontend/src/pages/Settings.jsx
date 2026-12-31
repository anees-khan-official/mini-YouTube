import { Lock, Palette, Play, Settings as SettingsIcon, Shield, UserRound } from 'lucide-react'
import { Link, useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import Loading from '../components/Loading.jsx'
import Account from './settings/Account.jsx'
import { Appearance, Playback, Privacy } from './settings/Preferences.jsx'
import Profile from './settings/Profile.jsx'

// needsLogin tabs change the account; the others only change this browser
const TABS = [
  { id: 'channel', label: 'Channel', icon: UserRound, content: Profile, needsLogin: true },
  { id: 'account', label: 'Account', icon: Lock, content: Account, needsLogin: true },
  { id: 'playback', label: 'Playback', icon: Play, content: Playback },
  { id: 'privacy', label: 'Privacy', icon: Shield, content: Privacy, needsLogin: true },
  { id: 'appearance', label: 'Appearance', icon: Palette, content: Appearance },
]

export default function Settings() {
  const { member, loading } = useAuth()
  const [params, setParams] = useSearchParams()
  const tabs = TABS.filter((tab) => member || !tab.needsLogin)
  const tab = tabs.find((item) => item.id === params.get('tab')) ?? tabs[0]
  const Content = tab.content

  if (loading) return <Loading />
  return (
    <div className="mx-auto max-w-220">
      <h1 className="mb-4 flex items-center gap-2.5"><SettingsIcon className="size-6 text-glow" />Settings</h1>
      <div className="md:flex md:items-start md:gap-6">
        <nav aria-label="Settings" className="mb-4 flex gap-2 overflow-x-auto [scrollbar-width:none] md:sticky md:top-21 md:mb-0 md:w-48 md:shrink-0 md:flex-col md:gap-1">
          {tabs.map(({ id, label, icon: Icon }) => (
            <button
              key={id}
              onClick={() => setParams({ tab: id }, { replace: true })}
              aria-current={tab.id === id ? 'page' : undefined}
              className={`flex shrink-0 cursor-pointer items-center gap-3 whitespace-nowrap rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${tab.id === id ? 'bg-accent text-white' : 'hover:bg-surface2'}`}
            >
              <Icon className="size-4.5" />{label}
            </button>
          ))}
        </nav>
        <div className="min-w-0 flex-1">
          {!member && (
            <div className="card mb-4 flex flex-wrap items-center justify-between gap-3 p-5">
              <p className="text-sm text-muted">Sign in to change your channel, password and privacy.</p>
              <Link to="/login" state={{ from: '/settings' }} className="btn btn-primary">Login</Link>
            </div>
          )}
          <Content key={tab.id} />
        </div>
      </div>
    </div>
  )
}
