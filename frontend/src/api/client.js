import axios from 'axios'

export const TOKEN_KEY = 'token'

const api = axios.create({ baseURL: '/api' })

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(undefined, (error) => {
  // An expired token makes even public requests fail: sign out, then retry reads as a guest
  if (error.response?.status === 401 && error.config.headers.Authorization) {
    localStorage.removeItem(TOKEN_KEY)
    window.dispatchEvent(new Event('session-expired'))
    if (error.config.method === 'get') {
      delete error.config.headers.Authorization
      return api(error.config)
    }
  }
  return Promise.reject(error)
})

export function errorMessage(error) {
  const data = error.response?.data
  if (data?.errors) {
    return Object.entries(data.errors).map(([field, message]) => `${field}: ${message}`).join(', ')
  }
  if (data?.detail) return data.detail
  if (!error.response && !navigator.onLine) return 'You are offline. Check your internet connection.'
  if (!error.response || error.response.status >= 500) {
    return 'The server is not responding. Please try again.'
  }
  return `Request failed (${error.response.status})`
}

export default api
