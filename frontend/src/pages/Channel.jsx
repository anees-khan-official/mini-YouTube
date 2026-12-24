import { Link, useParams, useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/useAuth.js'
import Avatar from '../components/Avatar.jsx'
import ChannelAnalytics from '../components/ChannelAnalytics.jsx'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Loading from '../components/Loading.jsx'
import Pagination from '../components/Pagination.jsx'
import SubscribeButton from '../components/SubscribeButton.jsx'
import VideoGrid, { VideoGridSkeleton } from '../components/VideoGrid.jsx'
import useApi from '../hooks/useApi.js'
import { formatCount, formatDate } from '../utils/format.js'

export default function Channel() {
  const { id } = useParams()
  const { user } = useAuth()
  const [params, setParams] = useSearchParams()
  const page = Math.max(Number(params.get('page')) || 1, 1)
  const channel = useApi(`/users/${encodeURIComponent(id)}`)
  const videos = useApi(`/users/${encodeURIComponent(id)}/videos`, { page: page - 1, size: 12 })

  if (channel.loading) return <Loading />
  if (channel.error) {
    return channel.error.response?.status === 404
      ? <EmptyState title="Account not found"><Link to="/" className="text-glow">Back to home</Link></EmptyState>
      : <ErrorMessage error={channel.error} onRetry={channel.reload} />
  }

  return (
    <>
      <header className="card mb-7 flex flex-wrap items-center gap-4 p-5">
        <Avatar name={channel.data.name} src={channel.data.avatarUrl} size="lg" />
        <div className="min-w-0 flex-1">
          <h1 className="truncate">{channel.data.name}</h1>
          <p className="mt-1 text-sm text-muted">{formatCount(channel.data.videoCount, 'video')} · Joined {formatDate(channel.data.joinedAt)}</p>
          {channel.data.about && <p className="mt-2 max-w-160 whitespace-pre-wrap text-sm wrap-anywhere">{channel.data.about}</p>}
        </div>
        <SubscribeButton key={id} channelId={channel.data.id} />
      </header>
      {user?.id === channel.data.id && <ChannelAnalytics />}
      {videos.loading && <VideoGridSkeleton />}
      {videos.error && <ErrorMessage error={videos.error} onRetry={videos.reload} />}
      {videos.data?.items.length === 0 && <EmptyState title="No public videos yet" />}
      {videos.data && (
        <>
          <VideoGrid videos={videos.data.items} />
          <Pagination page={page} totalPages={videos.data.totalPages} onChange={(next) => setParams({ page: next })} />
        </>
      )}
    </>
  )
}
