import api from './client.js'

const BASE = '/videos/upload/sessions'

/**
 * Uploads a file in chunks. `session` is a ref holding the server session id, so calling
 * this again after a failure continues from the last byte the server received.
 */
export async function uploadInChunks({ file, title, description, category, session, signal, onProgress, onFinishing }) {
  let state
  if (session.current) {
    try {
      state = (await api.get(`${BASE}/${session.current}`, { signal })).data
    } catch (error) {
      if (error.response?.status !== 404) throw error
      session.current = null
    }
  }
  if (!session.current) {
    const body = { filename: file.name, totalSize: file.size, title, description, category }
    // Not abortable: we need the id to delete a session the server has already created
    state = (await api.post(BASE, body)).data
    if (signal.aborted) {
      discardSession(state.sessionId)
      signal.throwIfAborted()
    }
    session.current = state.sessionId
  }

  const url = `${BASE}/${session.current}`
  let sent = state.receivedBytes
  onProgress(sent)
  while (sent < file.size) {
    const start = sent
    const response = await api.put(url, file.slice(start, start + state.maxChunkSize), {
      params: { offset: start },
      headers: { 'Content-Type': 'application/octet-stream' },
      signal,
      onUploadProgress: (event) => onProgress(start + event.loaded),
    })
    sent = response.data.receivedBytes
    onProgress(sent)
  }

  onFinishing()
  try {
    const video = (await api.post(`${url}/complete`, null, { signal })).data
    session.current = null
    return video
  } catch (error) {
    // The server drops the session when it rejects the file
    await api.get(url).catch((lookup) => {
      if (lookup.response?.status === 404) session.current = null
    })
    throw error
  }
}

/** Cancels on the server. It may still be writing the aborted chunk, so retry while busy. */
export async function discardSession(id, attempts = 5) {
  try {
    await api.delete(`${BASE}/${id}`)
  } catch (error) {
    if (error.response?.status === 409 && attempts > 1) {
      await new Promise((resolve) => setTimeout(resolve, 1000))
      await discardSession(id, attempts - 1)
    }
    // Otherwise the server removes it after 24 hours
  }
}
