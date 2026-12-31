import { BellRing } from 'lucide-react'
import { useAuth } from '../auth/useAuth.js'
import { usePermissions } from '../permissions/usePermissions.js'
import useToggle from '../hooks/useToggle.js'
import { formatCount } from '../utils/format.js'

/** Hidden on your own channel. */
export default function SubscribeButton({ channelId }) {
  const { user } = useAuth()
  const { gate } = usePermissions()
  const url = `/users/${channelId}/subscription`
  const { state, busy, switchTo } = useToggle(url)
  if (!state || user?.id === channelId) return null
  const mayChange = gate('LIKE') !== 'hide'

  return (
    <div className="flex shrink-0 items-center gap-2.5">
      {mayChange && (
        <button
          className={`btn ${state.subscribed ? 'btn-ghost' : 'btn-primary'}`}
          onClick={() => switchTo(url, !state.subscribed, 'LIKE')}
          aria-pressed={state.subscribed}
          disabled={busy}
        >
          {state.subscribed && <BellRing className="size-4" />}
          {state.subscribed ? 'Subscribed' : 'Subscribe'}
        </button>
      )}
      {state.subscribers > 0 && <span className="text-xs text-muted max-sm:hidden">{formatCount(state.subscribers, 'subscriber')}</span>}
    </div>
  )
}
