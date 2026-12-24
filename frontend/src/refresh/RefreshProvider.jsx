import { useCallback, useMemo, useRef, useState } from 'react'
import { RefreshContext } from './useRefresh.js'

/** Fetches the page's data again without reloading the page, so sign-in and uploads stay. */
export default function RefreshProvider({ children }) {
  const [version, setVersion] = useState(0)
  const pending = useRef(new Set())

  const track = useCallback((request) => {
    pending.current.add(request)
    request.finally(() => pending.current.delete(request))
  }, [])

  const refresh = useCallback(async () => {
    setVersion((v) => v + 1)
    // a short minimum so the indicator can be seen
    await new Promise((resolve) => setTimeout(resolve, 600))
    await Promise.allSettled([...pending.current])
  }, [])

  const value = useMemo(() => ({ version, track, refresh }), [version, track, refresh])
  return <RefreshContext.Provider value={value}>{children}</RefreshContext.Provider>
}
