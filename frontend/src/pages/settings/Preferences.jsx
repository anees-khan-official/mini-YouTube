import { Monitor, Moon, Sun } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import api from '../../api/client.js'
import { useAuth } from '../../auth/useAuth.js'
import ClearHistory from '../../components/ClearHistory.jsx'
import ErrorMessage from '../../components/ErrorMessage.jsx'
import Toggle from '../../components/Toggle.jsx'
import useTheme from '../../hooks/useTheme.js'
import { setPreference, usePreferences } from '../../utils/preferences.js'
import { Card } from './Panel.jsx'

export function Playback() {
  const preferences = usePreferences()
  return (
    <>
      <Card title="Video player" hint="Remembered in this browser.">
        <Toggle label="Autoplay" hint="Start a video as soon as it opens. Some browsers wait for a click first." checked={preferences.autoplay} onChange={(value) => setPreference('autoplay', value)} />
        <Toggle label="Autoplay next video" hint="When a video ends, the next one starts after 5 seconds." checked={preferences.autoplayNext} onChange={(value) => setPreference('autoplayNext', value)} />
        <Toggle label="Data saver" hint="Keep automatic quality at the lowest setting. You can still choose another in the player." checked={preferences.dataSaver} onChange={(value) => setPreference('dataSaver', value)} />
        <label className="field mt-3 max-w-52">
          Normal speed
          <select className="input" value={preferences.speed} onChange={(event) => setPreference('speed', Number(event.target.value))}>
            {[0.5, 0.75, 1, 1.25, 1.5, 2].map((speed) => <option key={speed} value={speed}>{speed === 1 ? '1x (normal)' : `${speed}x`}</option>)}
          </select>
        </label>
      </Card>
      <Card title="Notifications">
        <Toggle label="Number on the bell" hint="Show how many new videos your subscriptions have." checked={preferences.badge} onChange={(value) => setPreference('badge', value)} />
      </Card>
    </>
  )
}

export function Privacy() {
  const { user, updateUser } = useAuth()
  const [state, setState] = useState({})

  async function save(saveHistory) {
    setState({ busy: true })
    try {
      updateUser((await api.put('/me/preferences', { saveHistory })).data)
      setState({})
    } catch (error) {
      setState({ error })
    }
  }

  return (
    <Card title="Watch history" hint="Only you can see your history.">
      <Toggle label="Save watch history" hint="When off, videos you watch are not added. Views are still counted." checked={user.saveHistory} onChange={save} disabled={state.busy} />
      {state.error && <ErrorMessage error={state.error} />}
      <div className="mt-4 flex flex-wrap items-center gap-2.5">
        <Link to="/history" className="btn btn-ghost btn-sm">View history</Link>
        <ClearHistory onCleared={() => setState({ cleared: true })} />
      </div>
      {state.cleared && <p role="status" className="mt-3 text-sm font-semibold text-emerald-500">Your history was cleared.</p>}
    </Card>
  )
}

export function Appearance() {
  const [, setTheme, choice] = useTheme()
  return (
    <Card title="Theme" hint="Remembered in this browser.">
      <div className="flex flex-wrap gap-2.5" role="group" aria-label="Theme">
        {[['dark', 'Black theme', Moon], ['light', 'White theme', Sun], ['system', 'Same as device', Monitor]].map(([value, label, Icon]) => (
          <button key={value} onClick={() => setTheme(value)} aria-pressed={choice === value} className={`chip ${choice === value ? 'chip-on' : ''}`}>
            <Icon className="size-4" />{label}
          </button>
        ))}
      </div>
    </Card>
  )
}
