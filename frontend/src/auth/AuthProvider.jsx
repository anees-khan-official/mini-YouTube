import { useEffect, useState } from 'react'
import api, { TOKEN_KEY } from '../api/client.js'
import { AuthContext } from './useAuth.js'

export default function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(() => Boolean(localStorage.getItem(TOKEN_KEY)))

  useEffect(() => {
    const signOut = () => setUser(null)
    window.addEventListener('session-expired', signOut)
    if (localStorage.getItem(TOKEN_KEY)) {
      api.get('/auth/me')
        .then((response) => setUser(response.data))
        .catch(() => {})
        .finally(() => setLoading(false))
    }
    return () => window.removeEventListener('session-expired', signOut)
  }, [])

  /** Keeps a new token, after login or after a password change. */
  function startSession(data) {
    localStorage.setItem(TOKEN_KEY, data.token)
    setUser(data.user)
  }

  async function authenticate(path, form) {
    startSession((await api.post(path, form)).data)
  }

  const value = {
    user,
    // a guest account is a temporary account for a visitor: it is not somebody who signed in
    member: Boolean(user && !user.guest),
    loading,
    startSession,
    updateUser: setUser,
    login: (form) => authenticate('/auth/login', form),
    register: (form) => authenticate('/auth/register', form),
    logout: () => {
      localStorage.removeItem(TOKEN_KEY)
      setUser(null)
    },
  }

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
