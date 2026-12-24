import { useCallback, useEffect, useRef, useState } from 'react'
import api from '../api/client.js'

const PAGE_SIZE = 10
const AHEAD = 3 // how many shorts are kept ready after the one on screen

/**
 * The endless list of shorts, newest first. When the last one is reached it begins again from the
 * newest, so videos uploaded in the meantime show up. startId, when given, comes first.
 */
export default function useShortsFeed(startId, category, active) {
  const [items, setItems] = useState([]) // [{ key, video }]; a video can come round again
  const [error, setError] = useState(null)
  const [empty, setEmpty] = useState(false)
  const next = useRef({ page: 0, cycle: 0, count: 0 })
  const busy = useRef(false)

  const load = useCallback(async () => {
    if (busy.current) return
    busy.current = true
    setError(null)
    try {
      const { page, cycle, count } = next.current
      const found = []
      if (startId && count === 0) {
        // a link to a short that is gone just starts with the newest
        const first = await api.get(`/videos/${encodeURIComponent(startId)}`).catch(() => null)
        if (first) found.push(first.data)
      }
      const { data } = await api.get('/videos', {
        params: { category: category || undefined, length: 'SHORT', page, size: PAGE_SIZE },
      })
      // the one that was asked for does not come twice in the first round
      found.push(...data.items.filter((video) => cycle > 0 || String(video.id) !== startId))
      const playable = found.filter((video) => video.streamingStatus === 'AVAILABLE')
      const more = page + 1 < data.totalPages
      next.current = { page: more ? page + 1 : 0, cycle: more ? cycle : cycle + 1, count: count + playable.length }
      setItems((old) => [...old, ...playable.map((video, i) => ({ key: count + i, video }))])
      if (next.current.count === 0 && !more) setEmpty(true)
    } catch (failure) {
      setError(failure)
    } finally {
      busy.current = false
    }
  }, [startId, category])

  useEffect(() => {
    if (!empty && !error && active >= items.length - AHEAD) load()
  }, [active, items, empty, error, load])

  return { items, error, empty, retry: load }
}
