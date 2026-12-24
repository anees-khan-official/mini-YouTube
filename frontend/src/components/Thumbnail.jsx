import { Film } from 'lucide-react'
import { useState } from 'react'
import { formatDuration } from '../utils/format.js'

export default function Thumbnail({ video, className = '' }) {
  const [failed, setFailed] = useState(null) // the URL that could not be loaded
  const url = video.thumbnailUrl && failed !== video.thumbnailUrl ? video.thumbnailUrl : null
  const duration = formatDuration(video.durationSeconds)

  return (
    <div className={`thumb relative aspect-video overflow-clip rounded-lg bg-surface2 shadow-card ${className}`}>
      {url ? (
        <>
          {/* a blurred copy fills the sides of portrait videos */}
          <img src={url} alt="" aria-hidden="true" className="absolute inset-0 size-full scale-110 object-cover blur-xl brightness-50" />
          <img src={url} alt="" loading="lazy" onError={() => setFailed(url)} className="relative size-full object-contain transition duration-300 group-hover:scale-[1.03]" />
        </>
      ) : (
        <div className="grid size-full place-items-center text-muted">
          <Film className="size-7" aria-label="No thumbnail yet" />
        </div>
      )}
      {duration && <span className="absolute bottom-1.5 right-1.5 rounded-md border border-white/15 bg-black/65 backdrop-blur-sm px-1.5 py-0.5 text-[11px] sm:bottom-2 sm:right-2 sm:text-xs font-semibold text-white">{duration}</span>}
    </div>
  )
}
