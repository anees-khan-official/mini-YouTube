import { Link, useSearchParams } from 'react-router-dom'
import Avatar from '../components/Avatar.jsx'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import { SubscriptionsIcon } from '../components/icons.jsx'
import Pagination from '../components/Pagination.jsx'
import VideoGrid, { VideoGridSkeleton } from '../components/VideoGrid.jsx'
import useApi from '../hooks/useApi.js'

export default function Subscriptions() {
  const [search, setSearch] = useSearchParams()
  const page = Math.max(Number(search.get('page')) || 1, 1)
  const channels = useApi('/me/subscriptions')
  const videos = useApi('/me/subscriptions/videos', { page: page - 1, size: 20 })

  const error = channels.error ?? videos.error
  const reload = () => {
    channels.reload()
    videos.reload()
  }

  return (
    <>
      <h1 className="mb-4 flex items-center gap-2.5"><SubscriptionsIcon className="size-6 text-glow" />Subscriptions</h1>
      {(channels.loading || videos.loading) && <VideoGridSkeleton />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {channels.data?.length === 0 && (
        <EmptyState icon={SubscriptionsIcon} title="No subscriptions yet">Press Subscribe on a channel to follow it.</EmptyState>
      )}
      {channels.data?.length > 0 && videos.data && (
        <>
          <div className="mb-6 flex gap-4 overflow-x-auto pb-1">
            {channels.data.map((channel) => (
              <Link key={channel.id} to={`/channel/${channel.id}`} className="flex w-20 shrink-0 flex-col items-center gap-2 text-center text-xs">
                <Avatar name={channel.name} src={channel.avatarUrl} size="md" />
                <span className="w-full truncate">{channel.name}</span>
              </Link>
            ))}
          </div>
          {videos.data.items.length === 0 && <EmptyState title="These channels have no videos yet" />}
          <VideoGrid videos={videos.data.items} />
          <Pagination page={page} totalPages={videos.data.totalPages} onChange={(next) => setSearch({ page: next })} />
        </>
      )}
    </>
  )
}
