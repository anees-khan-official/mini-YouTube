import { useCallback, useEffect, useMemo, useState } from 'react'
import api from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import { useSite } from '../site/useSite.js'
import { PermissionsContext } from './usePermissions.js'

/**
 * Asks the server what this person may do (GET /api/permissions), again when somebody signs in or out
 * and when the site content is loaded again, so a switch an admin changed reaches open pages.
 * Nothing is decided here: the server refuses what is not allowed, this only keeps buttons that
 * would be refused out of sight.
 */
export default function PermissionsProvider({ children }) {
  const { user, member } = useAuth()
  const { saved } = useSite()
  const [answer, setAnswer] = useState(null) // { forUser, can, guestAccounts }
  const userId = user?.id ?? null

  useEffect(() => {
    let current = true
    api.get('/permissions')
      .then((response) => current && setAnswer({ forUser: userId, ...response.data }))
      // offline or a server problem: what was known stays
      .catch(() => {})
    return () => { current = false }
  }, [userId, saved])

  // an answer given for somebody else (before signing in or out) is not used
  const ready = Boolean(answer) && answer.forUser === userId

  const can = useCallback((action) => !ready || answer.can[action] !== false, [ready, answer])
  const gate = useCallback((action) => {
    if (can(action)) return 'allow'
    return member ? 'hide' : 'login'
  }, [can, member])

  const value = useMemo(() => ({
    ready,
    can,
    gate,
    guestAccounts: ready && answer.guestAccounts === true,
  }), [ready, answer, can, gate])
  return <PermissionsContext value={value}>{children}</PermissionsContext>
}
