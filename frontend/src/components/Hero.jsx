import { ArrowRight, ChevronLeft, ChevronRight, Flame, Play } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import useMediaQuery from '../hooks/useMediaQuery.js'
import useSwipe from '../hooks/useSwipe.js'
import { useSite } from '../site/useSite.js'
import { Wordmark } from './Logo.jsx'

/**
 * The banner of the home page. Phones show the most viewed videos; wider screens open with the
 * welcome art and then show them. It moves on by itself, and can be swiped or dragged.
 * featured may be empty, and then only the welcome art is left.
 */
export default function Hero({ featured = [], className = '' }) {
  const { site } = useSite()
  const { hero } = site
  const [index, setIndex] = useState(0)
  const [paused, setPaused] = useState(false)
  const phone = useMediaQuery('(max-width: 47.99rem)')
  const videos = featured.filter((video) => video.thumbnailUrl).slice(0, phone ? 4 : 3)
  // null is the welcome art
  const slides = phone && videos.length > 0 ? videos : [null, ...videos]
  const count = slides.length
  const slide = index % count
  const video = slides[slide]
  const first = featured[0]
  // a swipe to the left brings the next slide, to the right the one before
  const { offset, handlers } = useSwipe((step) => setIndex((slide + step + count) % count), count > 1)
  const dragging = offset !== 0
  const follow = { transform: `translateX(${offset}px)` }

  useEffect(() => {
    if (paused || dragging || count < 2 || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return undefined
    const timer = setTimeout(() => setIndex(slide + 1), 6000)
    return () => clearTimeout(timer)
  }, [slide, paused, dragging, count])

  return (
    <section
      aria-label="Featured"
      // only a resting mouse or the keyboard pauses it, so a finger's tap does not stop it for good
      onPointerEnter={(event) => event.pointerType === 'mouse' && setPaused(true)}
      onPointerLeave={(event) => event.pointerType === 'mouse' && setPaused(false)}
      onFocus={(event) => event.target.matches(':focus-visible') && setPaused(true)}
      onBlur={() => setPaused(false)}
      {...handlers}
      className={`hero on-media relative isolate flex min-h-48 touch-pan-y touch-pinch-zoom select-none overflow-clip rounded-2xl border border-white/15 bg-linear-to-r from-black via-[#140303] to-[#2a0505] text-white max-md:rounded-3xl md:aspect-[4.25] md:max-h-80 md:min-h-56 ${className}`}
    >
      {video && phone ? (
        // on phones the picture of the video fills the whole banner, shaded where the words are
        <div key={slide} style={follow} className="hero-art absolute inset-0 -z-10">
          <img src={video.thumbnailUrl} alt="" draggable={false} className="size-full object-cover object-[50%_35%]" />
          <span className="absolute inset-0 bg-linear-to-r from-black via-black/75 to-transparent" />
        </div>
      ) : (
        <div key={slide} style={follow} className="hero-art absolute inset-y-0 right-0 -z-10 w-[62%] md:w-[58%]">
          <img
            src={video ? video.thumbnailUrl : '/hero.jpg'}
            alt=""
            draggable={false}
            className={`size-full object-cover object-[65%_30%] [mask-image:linear-gradient(to_right,transparent,black_28%)] md:object-center`}
          />
        </div>
      )}

      <div style={follow} className="flex max-w-[68%] flex-col items-start justify-center px-4 py-5 md:max-w-[52%] md:px-9">
        {video ? (
          <>
            <p className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-widest text-[#ff8a80] max-md:text-[11px] max-md:tracking-wide max-md:text-white/75">
              <Flame className="size-4 fill-brand text-brand md:hidden" />Popular now
            </p>
            <p className="mt-1.5 line-clamp-2 text-2xl font-extrabold leading-tight wrap-anywhere md:text-3xl lg:text-4xl">{video.title}</p>
            <p className="mt-1 max-w-full truncate text-[13px] text-white/75 md:mt-1.5 md:text-base">{video.uploaderName}</p>
          </>
        ) : (
          <>
            {/* phones and wider screens have their own welcome */}
            <div className="md:hidden">
              <p className="text-sm font-medium">Welcome to</p>
              <p className="text-[32px] font-extrabold leading-tight tracking-tight"><Wordmark /></p>
              <p className="mt-1 text-xs text-white/85">{hero.tagline}</p>
            </div>
            <div className="max-md:hidden">
              <p className="text-4xl font-extrabold leading-[1.12] tracking-tight xl:text-[44px]">
                {hero.title1}<br /><span className="text-brand">{hero.title2}</span>
              </p>
              <p className="mt-2 text-lg text-white/85">{hero.tagline}</p>
            </div>
            <Link to="/trending" className="btn btn-primary mt-3.5 h-9 px-4 text-xs md:hidden">
              Explore Now<ArrowRight className="size-3.5" />
            </Link>
          </>
        )}
        <Link
          to={video ? `/watch/${video.id}` : first ? `/watch/${first.id}` : '/upload'}
          className={`btn btn-primary mt-3.5 h-10 px-4 text-[13px] md:mt-5 md:h-11 md:px-6 md:text-sm ${video ? '' : 'max-md:hidden'}`}
        >
          <Play className="size-3.5 fill-current" />{hero.buttonText}<ChevronRight className="size-4" />
        </Link>
      </div>

      {video && phone && (
        // a second way to the same video, for a finger; "Watch Now" is the one that is read out
        <Link to={`/watch/${video.id}`} style={follow} tabIndex={-1} aria-hidden="true" className="absolute right-[22%] top-1/2 -mt-6 grid size-12 place-items-center rounded-full border border-white/20 bg-black/55 backdrop-blur-sm">
          <Play className="size-5 fill-current" />
        </Link>
      )}

      {count > 1 && (
        <div className="absolute bottom-2.5 right-3 flex flex-col items-end gap-1.5 md:bottom-3.5 md:right-4">
          <div className="flex gap-2 max-md:hidden">
            {[['Previous slide', -1, ChevronLeft], ['Next slide', 1, ChevronRight]].map(([label, step, Arrow]) => (
              <button key={label} onClick={() => setIndex((slide + step + count) % count)} aria-label={label} className="grid size-9 place-items-center rounded-full border border-white/30 bg-black/45 backdrop-blur-sm transition hover:bg-white/20">
                <Arrow className="size-5" />
              </button>
            ))}
          </div>
          <div className="flex">
            {slides.map((entry, i) => (
              <button key={entry?.id ?? 'welcome'} onClick={() => setIndex(i)} aria-label={`Show slide ${i + 1}`} aria-current={i === slide} className="p-1">
                <span className={`block size-2 rounded-full md:size-2.5 ${i === slide ? 'bg-brand' : 'bg-white/45'}`} />
              </button>
            ))}
          </div>
        </div>
      )}
    </section>
  )
}
