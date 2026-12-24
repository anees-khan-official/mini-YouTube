import { Flame, Star } from 'lucide-react'
import { useSearchParams } from 'react-router-dom'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Pagination from '../components/Pagination.jsx'
import VideoGrid, { VideoGridSkeleton } from '../components/VideoGrid.jsx'
import useApi from '../hooks/useApi.js'

const LISTS = {
  recommended: { title: 'Recommended for You', icon: Flame, params: { length: 'LONG' } },
  trending: { title: 'Trending', icon: Star, params: { sort: 'TRENDING' } },
}

/** The "See All" pages of the home sections. */
export default function VideoList({ kind }) {
  const { title, icon: Icon, params } = LISTS[kind]
  const [search, setSearch] = useSearchParams()
  const page = Math.max(Number(search.get('page')) || 1, 1)
  const { data, error, loading, reload } = useApi('/videos', { ...params, page: page - 1, size: 20 })

  return (
    <>
      <h1 className="mb-4 flex items-center gap-2.5"><Icon className="size-6 fill-glow text-glow" />{title}</h1>
      {loading && <VideoGridSkeleton />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data?.items.length === 0 && <EmptyState title="No videos yet">Upload the first one.</EmptyState>}
      {data && (
        <>
          <VideoGrid videos={data.items} />
          <Pagination page={page} totalPages={data.totalPages} onChange={(next) => setSearch({ page: next })} />
        </>
      )}
    </>
  )
}
