import { useEffect } from 'react'
import api from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import { usePermissions } from '../permissions/usePermissions.js'

/**
 * When an admin allowed guests to do more than watch, a visitor without an account gets a temporary
 * guest account, so likes, comments and the rest work without signing in. It shows nothing.
 */
export default function GuestSession() {
  const { user, loading, startSession } = useAuth()
  const { guestAccounts } = usePermissions()
  const wanted = !loading && !user && guestAccounts

  useEffect(() => {
    if (!wanted) return
    // when it fails (guests were switched off just now) the visitor stays a plain visitor
    api.post('/auth/guest').then((response) => startSession(response.data)).catch(() => {})
    // startSession is made again on each render of the provider and does not change what it does
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [wanted])

  return null
}
