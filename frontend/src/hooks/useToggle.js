import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import api from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import { usePermissions } from '../permissions/usePermissions.js'
import useApi from './useApi.js'

/**
 * Something about a video or channel that can be switched on and off, such as a like.
 * switchTo sends the change; guests are taken to the login page first, and so is a guest account
 * that the server would refuse (needs: what the server checks for this change, such as 'LIKE').
 */
export default function useToggle(url) {
  const { user } = useAuth()
  const { gate } = usePermissions()
  const location = useLocation()
  const navigate = useNavigate()
  const { data } = useApi(url)
  const [changed, setChanged] = useState(null) // the answer to our last change
  const [busy, setBusy] = useState(false)
  // a refresh brings newer data, which then wins over the earlier answer
  const state = changed && changed.base === data ? changed.value : data

  async function switchTo(path, on, needs) {
    if (!user || (needs && gate(needs) === 'login')) {
      navigate('/login', { state: { from: location.pathname } })
      return
    }
    setBusy(true)
    try {
      const response = await (on ? api.put(path) : api.delete(path))
      setChanged({ base: data, value: { ...state, ...response.data } })
    } catch {
      // the button keeps showing what the server last confirmed
    } finally {
      setBusy(false)
    }
  }

  return { state, busy, switchTo }
}
