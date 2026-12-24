import { Flame, SearchX, Star, Upload, Zap } from 'lucide-react'
import { Link, useSearchParams } from 'react-router-dom'
import AccountResults from '../components/AccountResults.jsx'
import CategoryBar from '../components/CategoryBar.jsx'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Hero from '../components/Hero.jsx'
import Pagination from '../components/Pagination.jsx'
import Section from '../components/Section.jsx'
import ShortGrid from '../components/Shorts.jsx'
import VideoGrid, { VideoGridSkeleton } from '../components/VideoGrid.jsx'
import useApi from '../hooks/useApi.js'
import { categoryLabel, readCategory } from '../utils/categories.js'

/** A flame on phones and a star on wider screens. */
function TrendingIcon({ className }) {
  return (
    <>
      <Flame className={`${className} fill-orange-400 text-orange-500 md:hidden`} />
      <Star className={`${className} fill-blue text-blue max-md:hidden`} />
    </>
  )
}

/**
 * Videos of a minute or more fill "Recommended" and "Trending", shorter ones the Shorts section.
 * A search or a category shows one list of its matches instead.
 */
export default function Home() {
  const [params, setParams] = useSearchParams()
  const query = params.get('q') ?? ''
  const category = readCategory(params)
  const page = Math.max(Number(params.get('page')) || 1, 1)
  const front = !query && !category && page === 1

  const url = query ? '/videos/search' : '/videos'
  const filter = { query: query || undefined, category: category || undefined }
  const shorts = useApi(url, { ...filter, length: 'SHORT', size: 12 })
  const videos = useApi(url, { ...filter, length: 'LONG', page: page - 1, size: front ? 5 : 15 })
  const trending = useApi('/videos', { sort: 'TRENDING', length: 'LONG', size: 5 })
  const popular = useApi('/videos', { sort: 'TRENDING', size: 3 })

  const loading = shorts.loading || videos.loading
  const error = videos.error ?? shorts.error
  const empty = videos.data?.totalItems === 0 && shorts.data?.totalItems === 0

  const reload = () => {
    shorts.reload()
    videos.reload()
    trending.reload()
    popular.reload()
  }

  function goTo(next) {
    const target = new URLSearchParams(params)
    target.set('page', next)
    setParams(target)
  }

  /** Keeps the section in place when there is nothing long enough for it yet. */
  const placeholder = (
    <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-dashed border-line px-4 py-5 text-sm text-muted">
      <p>Videos of one minute or longer appear here.</p>
      <Link to="/upload" className="btn btn-ghost btn-sm"><Upload className="size-3.5" />Upload a video</Link>
    </div>
  )

  const shortsSection = page === 1 && shorts.data?.items.length > 0 && (
    <Section
      title="Shorts"
      icon={Zap}
      iconClass="fill-glow text-glow"
      to={!query && shorts.data.totalPages > 1 ? (category ? `/shorts?category=${category}` : '/shorts') : undefined}
    >
      <ShortGrid videos={shorts.data.items} />
    </Section>
  )

  return (
    <div className="flex flex-col">
      {!query && page === 1 && <Hero featured={popular.data?.items} className="order-2 mb-1 max-md:mb-4 md:order-1" />}
      {/* on phones the chips come above the banner */}
      <CategoryBar className="order-1 mb-1 max-md:-mt-3 md:order-2 md:mb-2" />

      <div className="order-3">
        {query && <h1 className="mb-5">Results for "{query}"</h1>}
        {query && <AccountResults key={query} query={query} />}
        {loading && <VideoGridSkeleton />}
        {error && <ErrorMessage error={error} onRetry={reload} />}
        {!loading && empty && (
          query
            ? <EmptyState icon={SearchX} title="No videos match your search">Try another word or category.</EmptyState>
            : <EmptyState title={category ? `No videos in ${categoryLabel(category)} yet` : 'No videos yet'}>Upload the first one.</EmptyState>
        )}

        {!loading && front && !empty && videos.data && (
          <>
            {/* phones show Trending first */}
            <div className="flex flex-col">
              <Section title="Recommended for You" icon={Flame} iconClass="fill-[#a32bff] text-[#a32bff]" to={videos.data.totalItems > 0 ? '/recommended' : undefined}>
                {videos.data.items.length > 0 ? <VideoGrid videos={videos.data.items} row /> : placeholder}
              </Section>
              <Section
                title="Trending Now"
                icon={TrendingIcon}
                after={<Flame className="size-5 shrink-0 fill-orange-400 text-orange-500 md:hidden" aria-hidden="true" />}
                to={trending.data?.totalItems > 0 ? '/trending' : undefined}
                className="max-md:order-first"
              >
                {trending.data?.items.length > 0 ? <VideoGrid videos={trending.data.items} avatar={false} row /> : placeholder}
              </Section>
            </div>
            {shortsSection}
          </>
        )}

        {!loading && !front && (
          <>
            {shortsSection}
            {videos.data?.items.length > 0 && (
              <Section title={query ? 'Videos' : category ? categoryLabel(category) : 'Latest videos'}>
                <VideoGrid videos={videos.data.items} />
                <Pagination page={page} totalPages={videos.data.totalPages} onChange={goTo} />
              </Section>
            )}
          </>
        )}
      </div>
    </div>
  )
}
