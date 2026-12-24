import VideoCard from './VideoCard.jsx'

const grid = 'grid gap-x-4 gap-y-5 sm:grid-cols-2 sm:gap-y-6 md:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5'
// one row on wider screens: cards that would start a second line are left out
const oneRow = 'sm:max-md:[&>*:nth-child(n+5)]:hidden md:max-lg:[&>*:nth-child(n+4)]:hidden lg:max-xl:[&>*:nth-child(n+5)]:hidden'

export default function VideoGrid({ videos, avatar, row = false }) {
  return (
    <div className={`${grid} ${row ? oneRow : ''}`}>
      {videos.map((video) => <VideoCard key={video.id} video={video} avatar={avatar} />)}
    </div>
  )
}

export function VideoGridSkeleton() {
  return (
    <div className={grid} role="status" aria-label="Loading">
      {Array.from({ length: 5 }, (_, i) => (
        <div key={i}>
          <div className="skeleton aspect-video" />
          <div className="skeleton mt-3 h-4 w-4/5" />
          <div className="skeleton mt-2 h-3 w-1/2" />
        </div>
      ))}
    </div>
  )
}
