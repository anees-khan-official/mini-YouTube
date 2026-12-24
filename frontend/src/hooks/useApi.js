import axios from 'axios'
import { useCallback, useEffect, useState } from 'react'
import api from '../api/client.js'
import { useRefresh } from '../refresh/useRefresh.js'

/** GET request with loading and error state. Old results are never shown for a new URL; a null URL asks nothing. */
export default function useApi(url, params) {
  const key = JSON.stringify([url, params ?? null])
  const [state, setState] = useState({ key: null })
  const [version, setVersion] = useState(0)
  const { version: pageVersion, track } = useRefresh()

  useEffect(() => {
    const controller = new AbortController()
    const [path, query] = JSON.parse(key)
    if (path === null) return undefined
    const request = api.get(path, { params: query, signal: controller.signal })
      .then((response) => setState({ key, data: response.data }))
      .catch((error) => {
        if (axios.isCancel(error)) return
        // a refresh that cannot reach the server keeps what is already on screen
        setState((previous) => (previous.key === key && previous.data && !(error.response?.status < 500)
          ? previous
          : { key, error }))
      })
    track(request)
    return () => controller.abort()
  }, [key, version, pageVersion, track])

  const reload = useCallback(() => setVersion((v) => v + 1), [])
  const loading = url !== null && state.key !== key
  return {
    data: state.key === key ? state.data : undefined,
    error: state.key === key ? state.error : undefined,
    loading,
    reload,
  }
}
