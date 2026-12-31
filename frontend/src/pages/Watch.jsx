import { LoaderCircle } from 'lucide-react'
import { useState } from 'react'
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import api from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import Avatar from '../components/Avatar.jsx'
import Comments from '../components/Comments.jsx'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Loading from '../components/Loading.jsx'
import Reactions from '../components/Reactions.jsx'
import SubscribeButton from '../components/SubscribeButton.jsx'
import Thumbnail from '../components/Thumbnail.jsx'
import Toggle from '../components/Toggle.jsx'
import UpNext from '../components/UpNext.jsx'
import Verified from '../components/Verified.jsx'
import VideoPlayer from '../components/VideoPlayer.jsx'
import useApi from '../hooks/useApi.js'
import useResume from '../hooks/useResume.js'
import { useCategoryLabel } from '../utils/categories.js'
import { formatAge, formatCount, formatDate, formatViews, statusLabels } from '../utils/format.js'
import { setPreference, usePreferences } from '../utils/preferences.js'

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

/** The playlist being played, with the current video marked. */
function PlaylistPanel({ playlist, currentId, className }) {
  const { items } = playlist.videos
  const position = items.findIndex((item) => String(item.id) === currentId) + 1

  return (
    <section aria-label={`Playlist ${playlist.name}`} className={`card p-3 ${className}`}>
      <p className="px-1 text-sm font-bold wrap-anywhere"><Link to={`/playlists/${playlist.id}`}>{playlist.name}</Link></p>
      <p className="mb-2 px-1 text-xs text-muted">{position > 0 ? `${position} / ${items.length}` : formatCount(items.length, 'video')}</p>
      <ol className="flex max-h-80 flex-col gap-1 overflow-y-auto">
        {items.map((item) => (
          <li key={item.id}>
            <Link to={`/watch/${item.id}?list=${playlist.id}`} aria-current={String(item.id) === currentId ? 'true' : undefined} className="group flex items-center gap-2.5 rounded-xl p-1 hover:bg-surface2 aria-current:bg-surface2">
              <Thumbnail video={item} className="w-24 shrink-0" />
              <span className="min-w-0 text-xs text-muted">
                <strong className="line-clamp-2 text-fg">{item.title}</strong>
                <span className="block truncate">{item.uploaderName}</span>
              </span>
            </Link>
          </li>
        ))}
      </ol>
    </section>
  )
}

function Related({ list, others }) {
  const preferences = usePreferences()

  return (
    <div>
      <div className="mb-2 flex flex-wrap items-center justify-between gap-x-4">
        <h2 className="font-bold">Related videos</h2>
        <div className="w-44">
          <Toggle label="Autoplay next" checked={preferences.autoplayNext} onChange={(value) => setPreference('autoplayNext', value)} />
        </div>
      </div>
      {list.loading && <Loading />}
      {list.error && <ErrorMessage error={list.error} onRetry={list.reload} />}
      {list.data && others.length === 0 && <p className="text-sm text-muted">No other videos yet.</p>}
      <div className="flex flex-col gap-3">
        {others.slice(0, 8).map((item) => (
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
    </div>
  )
}

export default function Watch() {
  const categoryLabel = useCategoryLabel()
  const { id } = useParams()
  const [search] = useSearchParams()
  const listId = search.get('list')
  const location = useLocation()
  const navigate = useNavigate()
  const { user } = useAuth()
  const preferences = usePreferences()
  const { data: video, error, loading, reload } = useApi(`/videos/${encodeURIComponent(id)}`)
  const [latest, setLatest] = useState(null)
  const { resumeAt, save } = useResume(video?.id)
  const related = useApi('/videos', { size: 30 })
  const { data: playlist } = useApi(listId && user ? `/me/playlists/${encodeURIComponent(listId)}` : null, { size: 100 })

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
  // the same category first
  const others = (related.data?.items.filter((item) => item.id !== video.id) ?? [])
    .sort((a, b) => (b.category === video.category) - (a.category === video.category))

  // Next in the playlist; without one, the first related video not yet shown in this run
  const played = location.state?.played ?? []
  const listed = playlist?.videos.items.findIndex((item) => item.id === video.id) ?? -1
  const next = listed >= 0
    ? playlist.videos.items[listed + 1]
    : others.find((item) => !played.includes(item.id))

  function playNext() {
    const query = listed >= 0 ? `?list=${playlist.id}` : ''
    navigate(`/watch/${next.id}${query}`, { state: { played: [...played, video.id], autoStart: true } })
  }

  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_23.75rem]">
      <div className="min-w-0">
        {video.streamingStatus !== 'AVAILABLE' ? (
          <div className="flex aspect-video flex-col items-center justify-center gap-3 rounded-2xl bg-surface2 p-4 text-center text-muted">
            {video.processingStatus !== 'FAILED' && <LoaderCircle className="size-8 animate-spin" />}
            <p>{statusLabels[video.processingStatus]}. It can be played once converted.</p>
          </div>
        ) : resumeAt === null ? (
          <div className="skeleton aspect-video w-full rounded-2xl" />
        ) : (
          <VideoPlayer
            key={video.hlsUrl ?? video.streamUrl}
            src={video.streamUrl}
            hlsUrl={video.hlsUrl}
            poster={video.thumbnailUrl}
            title={video.title}
            onRetry={reload}
            onView={recordView}
            resumeAt={resumeAt}
            onPosition={save}
            autoStart={location.state?.autoStart ?? false}
            endScreen={preferences.autoplayNext && next ? (close) => <UpNext video={next} onPlay={playNext} onCancel={close} /> : undefined}
          />
        )}

        <h1 className="mt-4.5 wrap-anywhere">{video.title}</h1>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
          <Channel id={video.uploaderId} name={video.uploaderName} verified={video.uploaderVerified} photo={video.uploaderAvatarUrl} />
          <div className="flex flex-wrap items-center gap-2">
            {video.streamingStatus === 'AVAILABLE' && <Reactions key={video.id} videoId={video.id} ownerId={video.uploaderId} />}
            <span className="btn btn-ghost">{formatViews(views)}</span>
          </div>
        </div>
        <div className="card mt-3.5 px-4 py-3.5 text-sm">
          <Link to={`/?category=${video.category}`} className="mr-2 rounded-lg bg-surface2 px-2.5 py-1 text-xs font-semibold">{categoryLabel(video.category)}</Link>
          <strong>{formatAge(video.createdAt)} · {formatDate(video.createdAt)}</strong>
          {video.processingStatus !== 'READY' && <span className="text-muted"> · {statusLabels[video.processingStatus]}</span>}
          <p className="mt-1 whitespace-pre-wrap text-muted wrap-anywhere">{video.description || 'No description.'}</p>
        </div>
        {/* above the comments on narrow screens, beside the player on wide ones */}
        {playlist && <PlaylistPanel playlist={playlist} currentId={id} className="mt-3.5 lg:hidden" />}
        {video.streamingStatus === 'AVAILABLE' && <div className="mt-6"><Comments key={video.id} videoId={video.id} /></div>}
      </div>
      <aside className="flex flex-col gap-5">
        {playlist && <PlaylistPanel playlist={playlist} currentId={id} className="max-lg:hidden" />}
        <Related list={related} others={others} />
      </aside>
    </div>
  )
}
