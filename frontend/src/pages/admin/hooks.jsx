import { useState } from 'react'
import api from '../../api/client.js'
import ErrorMessage from '../../components/ErrorMessage.jsx'

/** Page number and search text of a list. */
export function useList() {
  const [state, setState] = useState({ query: '', page: 1 })
  return {
    query: state.query,
    page: state.page,
    setQuery: (query) => setState({ query, page: 1 }),
    setPage: (page) => setState((previous) => ({ ...previous, page })),
  }
}

/** Runs one admin action; shows what went wrong; calls done when it worked. */
export function useAction(done) {
  const [state, setState] = useState({})
  async function run(request, confirm) {
    if (confirm && !window.confirm(confirm)) return
    setState({ busy: true })
    try {
      await request()
      setState({})
      done?.()
    } catch (error) {
      setState({ error })
    }
  }
  return { run, busy: state.busy, error: state.error, view: state.error && <ErrorMessage error={state.error} /> }
}

export const send = (method, url, body) => () => api[method](url, body)
