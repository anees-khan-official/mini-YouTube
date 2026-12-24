import { Link } from 'react-router-dom'
import { formatAge, formatViews } from '../utils/format.js'
import Avatar from './Avatar.jsx'
import CardMenu from './CardMenu.jsx'
import Thumbnail from './Thumbnail.jsx'
import Verified from './Verified.jsx'

/** The picture with the channel, title and counts under it. Phones also get a menu of actions. */
export default function VideoCard({ video, avatar = true }) {
  const channel = `/channel/${video.uploaderId}`
  return (
    <article className="video-card group">
      <Link to={`/watch/${video.id}`} tabIndex={-1} aria-hidden="true" className="block">
        <Thumbnail video={video} className="max-sm:rounded-xl" />
      </Link>
      <div className="mt-2.5 flex gap-3 sm:mt-3">
        {/* phones show the channel picture on every card */}
        <Link to={channel} tabIndex={-1} aria-hidden="true" className={`shrink-0 ${avatar ? '' : 'sm:hidden'}`}>
          <Avatar name={video.uploaderName} src={video.uploaderAvatarUrl} />
        </Link>
        <div className="min-w-0 flex-1">
          <h3 className="line-clamp-2 text-sm font-semibold leading-snug wrap-anywhere sm:text-[13.5px]"><Link to={`/watch/${video.id}`}>{video.title}</Link></h3>
          <p className="mt-1 flex items-center gap-1 text-xs text-muted sm:mt-1.5">
            <Link to={channel} className="truncate hover:text-fg">{video.uploaderName}</Link>
            <Verified show={video.uploaderVerified} />
          </p>
          <p className="mt-0.5 text-xs text-muted">{formatViews(video.views)} • {formatAge(video.createdAt)}</p>
        </div>
        <CardMenu video={video} className="sm:hidden" />
      </div>
    </article>
  )
}
