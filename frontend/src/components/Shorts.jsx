import { Film, Play, Zap } from 'lucide-react'
import { Link } from 'react-router-dom'
import { formatDuration, formatViews } from '../utils/format.js'
import Avatar from './Avatar.jsx'

const grid = 'grid grid-cols-[repeat(auto-fill,minmax(9.5rem,1fr))] gap-4'
// one row on wider screens: six shorts at most, fewer where the space is narrower
const oneRow = 'md:max-lg:grid-cols-4 md:max-lg:[&>*:nth-child(n+5)]:hidden lg:max-xl:grid-cols-5 lg:max-xl:[&>*:nth-child(n+6)]:hidden xl:grid-cols-6 xl:[&>*:nth-child(n+7)]:hidden'

export function ShortsHeading({ children }) {
  return (
    <div className="mb-4 flex items-center gap-3">
      <h2 className="flex items-center gap-2 text-xl font-bold"><Zap className="size-5 fill-[#ff2d55] text-[#ff2d55] light:fill-fg light:text-fg" />Shorts</h2>
      <span className="h-px flex-1 bg-line" />
      {children}
    </div>
  )
}

function ShortCard({ video }) {
  return (
    <article className="short group relative aspect-9/16 overflow-clip rounded-xl bg-neutral-900 text-white shadow-card max-md:rounded-2xl max-md:border max-md:border-line">
      <Link to={`/shorts/${video.id}`} className="absolute inset-0">
        {video.thumbnailUrl
          ? <img src={video.thumbnailUrl} alt="" loading="lazy" className="size-full object-cover transition duration-300 group-hover:scale-105" />
          : <span className="grid size-full place-items-center text-white/50"><Film className="size-7" /></span>}
        <span className="absolute inset-x-0 bottom-0 bg-linear-to-t from-black/90 via-black/50 to-transparent px-2.5 pb-2 pt-12">
          <span className="line-clamp-2 text-[13px] font-bold leading-snug">{video.title}</span>
          <span className="mt-1.5 flex items-center gap-1 text-xs font-semibold text-white/85"><Play className="size-3 fill-current" />{formatViews(video.views).replace(/ views?$/, '')}</span>
        </span>
      </Link>
      <Link to={`/channel/${video.uploaderId}`} title={video.uploaderName} aria-label={video.uploaderName} className="absolute right-2 top-2 rounded-full ring-2 ring-white/80 max-md:hidden">
        <Avatar name={video.uploaderName} src={video.uploaderAvatarUrl} />
      </Link>
      {/* phones show the length in that corner */}
      {video.durationSeconds > 0 && (
        <span className="pointer-events-none absolute right-2 top-2 rounded-lg bg-black/65 px-2 py-0.5 text-xs font-semibold backdrop-blur-sm md:hidden">{formatDuration(video.durationSeconds)}</span>
      )}
    </article>
  )
}

export default function ShortGrid({ videos, row = false }) {
  return <div className={`${grid} ${row ? oneRow : ''}`}>{videos.map((video) => <ShortCard key={video.id} video={video} />)}</div>
}
