import { WifiOff } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useRefresh } from '../refresh/useRefresh.js'

/** Says when the connection is lost, and fetches the page's data again when it returns. */
export default function OfflineBanner() {
  const [online, setOnline] = useState(() => navigator.onLine)
  const { refresh } = useRefresh()

  useEffect(() => {
    const lost = () => setOnline(false)
    const back = () => {
      setOnline(true)
      refresh()
    }
    window.addEventListener('offline', lost)
    window.addEventListener('online', back)
    return () => {
      window.removeEventListener('offline', lost)
      window.removeEventListener('online', back)
    }
  }, [refresh])

  if (online) return null
  return (
    <p role="status" className="flex items-center justify-center gap-2 bg-amber-500/15 px-4 py-2 text-sm text-amber-500">
      <WifiOff className="size-4" />You are offline. Check your internet connection.
    </p>
  )
}
