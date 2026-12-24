import { Clock, History, ThumbsUp } from 'lucide-react'
import { useSearchParams } from 'react-router-dom'
import ClearHistory from '../components/ClearHistory.jsx'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Pagination from '../components/Pagination.jsx'
import VideoGrid, { VideoGridSkeleton } from '../components/VideoGrid.jsx'
import useApi from '../hooks/useApi.js'

const SHELVES = {
  history: { title: 'History', icon: History, url: '/me/history', empty: 'Videos you watch while signed in appear here.' },
  liked: { title: 'Liked Videos', icon: ThumbsUp, url: '/me/liked', empty: 'Press Like under a video to keep it here.' },
  'watch-later': { title: 'Watch Later', icon: Clock, url: '/me/watch-later', empty: 'Press Watch later under a video to keep it here.' },
}

/** History, Liked Videos and Watch Later. */
export default function Library({ kind }) {
  const { title, icon: Icon, url, empty } = SHELVES[kind]
  const [search, setSearch] = useSearchParams()
  const page = Math.max(Number(search.get('page')) || 1, 1)
  const { data, error, loading, reload } = useApi(url, { page: page - 1, size: 20 })

  return (
    <>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <h1 className="flex items-center gap-2.5"><Icon className="size-6 text-glow" />{title}</h1>
        {kind === 'history' && data?.totalItems > 0 && <ClearHistory onCleared={reload} />}
      </div>
      {loading && <VideoGridSkeleton />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data?.items.length === 0 && <EmptyState icon={Icon} title="Nothing here yet">{empty}</EmptyState>}
      {data && (
        <>
          <VideoGrid videos={data.items} />
          <Pagination page={page} totalPages={data.totalPages} onChange={(next) => setSearch({ page: next })} />
        </>
      )}
    </>
  )
}
