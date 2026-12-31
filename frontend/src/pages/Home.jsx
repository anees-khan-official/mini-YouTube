import { Play, SearchX, Star, TrendingUp, Upload, Zap } from 'lucide-react'
import { Link, useSearchParams } from 'react-router-dom'
import AccountResults from '../components/AccountResults.jsx'
import CategoryBar from '../components/CategoryBar.jsx'
import EmptyState from '../components/EmptyState.jsx'
import ErrorMessage from '../components/ErrorMessage.jsx'
import Hero from '../components/Hero.jsx'
import { FireIcon, RisingIcon } from '../components/icons.jsx'
import Pagination from '../components/Pagination.jsx'
import Section from '../components/Section.jsx'
import ShortGrid from '../components/Shorts.jsx'
import TrendingPanel from '../components/TrendingPanel.jsx'
import VideoGrid, { VideoGridSkeleton } from '../components/VideoGrid.jsx'
import useApi from '../hooks/useApi.js'
import useMediaQuery from '../hooks/useMediaQuery.js'
import { usePermissions } from '../permissions/usePermissions.js'
import { readCategory, useCategoryLabel } from '../utils/categories.js'

/** A flame on phones and a rising line on wider screens. */
function TrendingIcon({ className }) {
  return (
    <>
      <FireIcon className={`${className} md:hidden`} />
      <TrendingUp className={`${className} text-glow max-md:hidden`} strokeWidth={2.6} />
    </>
  )
}

/** The gold star of the design. */
function RecommendedIcon({ className }) {
  return <Star className={`${className} fill-amber-400 text-amber-400 light:fill-fg light:text-fg`} />
}

/** Keeps a section in place when there is nothing long enough for it yet. */
function Placeholder({ art, decoration }) {
  const { gate } = usePermissions()
  return (
    <div className="placeholder-card relative flex flex-wrap items-center justify-between gap-3 overflow-clip rounded-xl border border-dashed border-line px-4 py-5 text-sm text-muted max-md:flex-nowrap max-md:justify-start max-md:gap-4 max-md:rounded-2xl max-md:border-solid">
      <span aria-hidden="true" className={`${decoration} md:hidden`} />
      <span aria-hidden="true" className="grid w-16 shrink-0 place-items-center md:hidden">{art}</span>
      <div className="relative flex min-w-0 flex-1 flex-wrap items-center justify-between gap-3 max-md:flex-col max-md:items-start">
        <p>Videos of one minute or longer appear here.</p>
        {gate('UPLOAD') !== 'hide' && (
          <Link to="/upload" className="btn btn-ghost btn-sm max-md:h-10 max-md:border-glow/70 max-md:px-5 max-md:text-[13px]"><Upload className="size-3.5 max-md:size-4 max-md:text-glow" />Upload a video</Link>
        )}
      </div>
    </div>
  )
}

const trendingArt = <Placeholder art={<RisingIcon className="size-12 text-brand" />} decoration="card-wave" />
const recommendedArt = (
  <Placeholder
    art={<span className="grid size-14 place-items-center rounded-full bg-linear-to-br from-[#ff3b30] to-accent2 text-white shadow-lg shadow-accent/40"><Play className="size-6 fill-current" /></span>}
    decoration="card-dots"
  />
)

/**
 * Videos of a minute or more fill "Recommended" and "Trending", shorter ones the Shorts section.
 * A search or a category shows one list of its matches instead.
 */
export default function Home() {
  const categoryLabel = useCategoryLabel()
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
  const popular = useApi('/videos', { sort: 'TRENDING', size: 4 })
  const phone = useMediaQuery('(max-width: 47.99rem)')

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

  const shortsSection = page === 1 && shorts.data?.items.length > 0 && (
    <Section
      title="Shorts"
      icon={Zap}
      iconClass="fill-[#ff2d55] text-[#ff2d55] light:fill-fg light:text-fg"
      to={!query && shorts.data.totalPages > 1 ? (category ? `/shorts?category=${category}` : '/shorts') : undefined}
      phoneTo={query ? undefined : category ? `/shorts?category=${category}` : '/shorts'}
    >
      <ShortGrid videos={shorts.data.items} row={front} />
    </Section>
  )

  return (
    <div className="flex flex-col">
      {/* the chips come above the banner; wide screens show the trending list beside it */}
      <CategoryBar className="order-1 mb-1 max-md:-mt-3 md:mb-2" />
      {!query && page === 1 && (
        <div className="order-2 mb-4 grid gap-4 md:mb-6 xl:grid-cols-[minmax(0,1fr)_21rem]">
          <Hero featured={popular.data?.items} className="xl:aspect-auto xl:h-auto xl:max-h-none" />
          <TrendingPanel videos={popular.data?.items} className="max-xl:hidden" />
        </div>
      )}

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
            {/* phones show Trending first, wide screens too */}
            <div className="flex flex-col">
              <Section title="Recommended For You" icon={RecommendedIcon} to={videos.data.totalItems > 0 ? '/recommended' : undefined} phoneTo="/recommended">
                {videos.data.items.length > 0 ? <VideoGrid videos={videos.data.items} row /> : recommendedArt}
              </Section>
              <Section
                title={phone ? 'Trending Now' : 'Trending This Week'}
                icon={TrendingIcon}
                to={trending.data?.totalItems > 0 ? '/trending' : undefined}
                phoneTo="/trending"
                className="order-first"
              >
                {trending.data?.items.length > 0 ? <VideoGrid videos={trending.data.items} row /> : trendingArt}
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
