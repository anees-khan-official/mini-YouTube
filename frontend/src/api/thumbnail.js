import api from './client.js'

export function uploadThumbnail(videoId, file) {
  const form = new FormData()
  form.append('file', file)
  return api.put(`/videos/${videoId}/thumbnail`, form)
}
