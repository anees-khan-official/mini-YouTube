import { ArrowRight, Flame } from 'lucide-react'
import { Link } from 'react-router-dom'
import { formatAge, formatDuration, formatViews } from '../utils/format.js'

/** A short has its own player; everything else opens the normal one. */
const pathOf = (video) => (video.durationSeconds != null && video.durationSeconds < 60 ? `/shorts/${video.id}` : `/watch/${video.id}`)

/**
 * "Trending Now" beside the banner of wide screens: the most viewed videos, numbered.
 * Phones show their own "Trending Now" section instead, so this is hidden there.
 */
export default function TrendingPanel({ videos = [], className = '' }) {
  const list = videos.slice(0, 4)
  if (list.length === 0) return null
  return (
    <aside aria-label="Trending now" className={`card flex flex-col p-4 ${className}`}>
      <div className="mb-2.5 flex items-center justify-between gap-3">
        <h2 className="flex items-center gap-2 text-[17px] font-bold">
          <Flame className="size-5.5 fill-[#ff5a36] text-[#ff5a36] light:fill-fg light:text-fg" />Trending Now
        </h2>
        <Link to="/trending" className="flex items-center gap-1.5 text-[13px] font-semibold text-glow hover:underline">See All<ArrowRight className="size-4" /></Link>
      </div>
      <ol className="flex min-h-0 flex-1 flex-col justify-between gap-1.5">
        {list.map((video, index) => (
          <li key={video.id}>
            <Link to={pathOf(video)} className="group flex items-center gap-3 rounded-xl p-1 transition hover:bg-surface2/70">
              <span className="w-4 shrink-0 text-center text-lg font-bold text-muted">{index + 1}</span>
              <span className="relative aspect-video w-24 shrink-0 overflow-clip rounded-lg bg-surface2">
                {video.thumbnailUrl && <img src={video.thumbnailUrl} alt="" loading="lazy" className="size-full object-cover transition duration-300 group-hover:scale-105" />}
                {video.durationSeconds > 0 && (
                  <span className="absolute bottom-1 right-1 rounded bg-black/70 px-1 text-[10px] font-semibold text-white">{formatDuration(video.durationSeconds)}</span>
                )}
              </span>
              <span className="min-w-0">
                <span className="line-clamp-2 text-[13px] font-semibold leading-snug wrap-anywhere">{video.title}</span>
                <span className="mt-0.5 block truncate text-[11.5px] text-muted">{formatViews(video.views)} • {formatAge(video.createdAt)}</span>
              </span>
            </Link>
          </li>
        ))}
      </ol>
    </aside>
  )
}
