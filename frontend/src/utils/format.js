export function formatDuration(seconds) {
  if (seconds == null) return ''
  const total = Math.floor(seconds)
  const h = Math.floor(total / 3600)
  const m = Math.floor((total % 3600) / 60)
  const s = String(total % 60).padStart(2, '0')
  return h ? `${h}:${String(m).padStart(2, '0')}:${s}` : `${m}:${s}`
}

const compact = new Intl.NumberFormat('en', { notation: 'compact', maximumFractionDigits: 1 })

export const formatViews = (views) => `${compact.format(views)} ${views === 1 ? 'view' : 'views'}`

export const formatCount = (count, word) => `${count} ${word}${count === 1 ? '' : 's'}`

export const formatDate = (value) => new Date(value).toLocaleDateString()

/** "Today", "3 days ago", "2 months ago" */
export function formatAge(value) {
  const midnight = (date) => new Date(date).setHours(0, 0, 0, 0)
  const days = Math.max(Math.round((midnight(Date.now()) - midnight(value)) / 86_400_000), 0)
  if (days === 0) return 'Today'
  if (days === 1) return 'Yesterday'
  if (days < 7) return `${days} days ago`
  const [size, unit] = days < 30 ? [7, 'week'] : days < 365 ? [30, 'month'] : [365, 'year']
  return `${formatCount(Math.floor(days / size), unit)} ago`
}

export function formatSize(bytes) {
  if (bytes < 1024 * 1024) return `${Math.ceil(bytes / 1024)} KB`
  if (bytes < 1024 ** 3) return `${(bytes / 1024 ** 2).toFixed(1)} MB`
  return `${(bytes / 1024 ** 3).toFixed(2)} GB`
}

export const statusLabels = {
  PENDING: 'Waiting for processing',
  PROCESSING: 'Processing',
  READY: 'Ready',
  FAILED: 'Processing failed',
}
