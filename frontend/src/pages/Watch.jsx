import { LoaderCircle } from 'lucide-react'
import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import api from '../api/client.js'
import Avatar from '../components/Avatar.jsx'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Loading from '../components/Loading.jsx'
import Reactions from '../components/Reactions.jsx'
import SubscribeButton from '../components/SubscribeButton.jsx'
import Thumbnail from '../components/Thumbnail.jsx'
import Verified from '../components/Verified.jsx'
import VideoPlayer from '../components/VideoPlayer.jsx'
import useApi from '../hooks/useApi.js'
import { categoryLabel } from '../utils/categories.js'
import { formatAge, formatCount, formatDate, formatViews, statusLabels } from '../utils/format.js'

function Channel({ id, name, verified, photo }) {
  const { data } = useApi(`/users/${id}`)
  return (
    <div className="flex min-w-0 items-center gap-4">
      <Link to={`/channel/${id}`} className="flex min-w-0 items-center gap-3">
        <Avatar name={name} src={photo} />
        <span className="min-w-0">
          <span className="flex items-center gap-1">
            <strong className="truncate text-[14.5px]">{name}</strong>
            <Verified show={verified} />
          </span>
          {data && <span className="block text-xs text-muted">{formatCount(data.videoCount, 'video')}</span>}
        </span>
      </Link>
      <SubscribeButton key={id} channelId={id} />
    </div>
  )
}

function Related({ currentId }) {
  const { data, error, loading, reload } = useApi('/videos', { size: 9 })
  const others = data?.items.filter((item) => String(item.id) !== currentId).slice(0, 8) ?? []

  return (
    <aside>
      <h2 className="mb-3.5 font-bold">Related videos</h2>
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data && others.length === 0 && <p className="text-sm text-muted">No other videos yet.</p>}
      <div className="flex flex-col gap-3">
        {others.map((item) => (
          <Link key={item.id} to={`/watch/${item.id}`} className="group flex gap-3">
            <Thumbnail video={item} className="w-40 shrink-0 self-start rounded-xl" />
            <span className="min-w-0 text-xs text-muted">
              <strong className="mb-1 line-clamp-2 text-[13px] leading-snug text-fg">{item.title}</strong>
              <span className="block truncate">{item.uploaderName}</span>
              <span className="block">{formatViews(item.views)} · {formatAge(item.createdAt)}</span>
            </span>
          </Link>
        ))}
      </div>
    </aside>
  )
}

export default function Watch() {
  const { id } = useParams()
  const { data: video, error, loading, reload } = useApi(`/videos/${encodeURIComponent(id)}`)
  const [latest, setLatest] = useState(null)

  // Resolves to where the watched time of this play can be reported
  function recordView() {
    return api.post(`/videos/${video.id}/views`)
      .then(({ data }) => {
        setLatest({ id: video.id, views: data.views })
        return data.viewId ? { url: `/api/videos/${video.id}/views/${data.viewId}`, key: data.key } : null
      })
      .catch(() => null) // a missed count must not disturb playback
  }

  if (loading) return <Loading />
  if (error) {
    return error.response?.status === 404
      ? <EmptyState title="Video not found"><Link to="/" className="text-glow">Back to home</Link></EmptyState>
      : <ErrorMessage error={error} onRetry={reload} />
  }

  const views = Math.max(video.views, latest?.id === video.id ? latest.views : 0)

  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_23.75rem]">
      <div className="min-w-0">
        {video.streamingStatus === 'AVAILABLE' ? (
          <VideoPlayer
            key={video.hlsUrl ?? video.streamUrl}
            src={video.streamUrl}
            hlsUrl={video.hlsUrl}
            poster={video.thumbnailUrl}
            title={video.title}
            onRetry={reload}
            onView={recordView}
          />
        ) : (
          <div className="flex aspect-video flex-col items-center justify-center gap-3 rounded-2xl bg-surface2 p-4 text-center text-muted">
            {video.processingStatus !== 'FAILED' && <LoaderCircle className="size-8 animate-spin" />}
            <p>{statusLabels[video.processingStatus]}. It can be played once converted.</p>
          </div>
        )}

        <h1 className="mt-4.5 wrap-anywhere">{video.title}</h1>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
          <Channel id={video.uploaderId} name={video.uploaderName} verified={video.uploaderVerified} photo={video.uploaderAvatarUrl} />
          <div className="flex flex-wrap items-center gap-2">
            {video.streamingStatus === 'AVAILABLE' && <Reactions key={video.id} videoId={video.id} />}
            <span className="btn btn-ghost">{formatViews(views)}</span>
          </div>
        </div>
        <div className="card mt-3.5 px-4 py-3.5 text-sm">
          <Link to={`/?category=${video.category}`} className="mr-2 rounded-lg bg-surface2 px-2.5 py-1 text-xs font-semibold">{categoryLabel(video.category)}</Link>
          <strong>{formatAge(video.createdAt)} · {formatDate(video.createdAt)}</strong>
          {video.processingStatus !== 'READY' && <span className="text-muted"> · {statusLabels[video.processingStatus]}</span>}
          <p className="mt-1 whitespace-pre-wrap text-muted wrap-anywhere">{video.description || 'No description.'}</p>
        </div>
      </div>
      <Related currentId={id} />
    </div>
  )
}
