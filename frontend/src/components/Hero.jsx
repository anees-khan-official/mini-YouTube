import { ArrowRight, Play } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import useSwipe from '../hooks/useSwipe.js'

/**
 * The banner of the home page. The first slide is the welcome art; the others show the most
 * viewed videos. It moves on by itself, and can be swiped or dragged. featured may be empty.
 */
export default function Hero({ featured = [], className = '' }) {
  const [index, setIndex] = useState(0)
  const [paused, setPaused] = useState(false)
  const videos = featured.filter((video) => video.thumbnailUrl).slice(0, 3)
  const count = videos.length + 1
  const slide = index % count
  const video = slide > 0 ? videos[slide - 1] : null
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
      className={`relative isolate flex min-h-50 touch-pan-y touch-pinch-zoom select-none overflow-clip rounded-2xl border border-[#2a2380] bg-linear-to-r from-[#050436] via-[#07086a] to-[#0a0a80] text-white md:aspect-[4.25] md:max-h-80 md:min-h-56 ${className}`}
    >
      <div key={slide} style={follow} className="hero-art absolute inset-y-0 right-0 -z-10 w-[62%] md:w-[58%]">
        <img
          src={video ? video.thumbnailUrl : '/hero.jpg'}
          alt=""
          draggable={false}
          className="size-full object-cover object-[65%_30%] [mask-image:linear-gradient(to_right,transparent,black_28%)] md:object-center"
        />
      </div>

      <div style={follow} className="flex max-w-[64%] flex-col items-start justify-center px-4 py-5 md:max-w-[52%] md:px-9">
        {video ? (
          <>
            <p className="text-xs font-semibold uppercase tracking-widest text-[#c59bff]">Popular now</p>
            <p className="mt-1.5 line-clamp-2 text-xl font-extrabold leading-tight wrap-anywhere md:text-3xl lg:text-4xl">{video.title}</p>
            <p className="mt-1.5 truncate text-xs text-white/75 md:text-base">{video.uploaderName}</p>
          </>
        ) : (
          <>
            {/* phones and wider screens have their own welcome */}
            <div className="md:hidden">
              <p className="text-sm font-medium">Welcome to</p>
              <p className="text-[32px] font-extrabold leading-tight tracking-tight">Mini<span className="text-[#a32bff]">Tube</span></p>
              <p className="mt-1 text-xs text-white/85">Discover <span aria-hidden="true">•</span> Watch <span aria-hidden="true">•</span> Enjoy</p>
            </div>
            <div className="max-md:hidden">
              <p className="text-4xl font-extrabold leading-[1.12] tracking-tight xl:text-[44px]">
                Discover<br /><span className="text-[#a32bff]">Amazing Videos</span>
              </p>
              <p className="mt-2 text-lg text-white/85">Learn <span aria-hidden="true">•</span> Enjoy <span aria-hidden="true">•</span> Explore</p>
            </div>
            <Link to="/trending" className="btn btn-primary mt-3.5 h-9 px-4 text-xs md:hidden">
              Explore Now<ArrowRight className="size-3.5" />
            </Link>
          </>
        )}
        <Link
          to={video ? `/watch/${video.id}` : first ? `/watch/${first.id}` : '/upload'}
          className={`btn btn-primary mt-3 h-9 px-4 text-xs md:mt-5 md:h-11 md:px-6 md:text-sm ${video ? '' : 'max-md:hidden'}`}
        >
          <Play className="size-3.5 fill-current" />Watch Now
        </Link>
      </div>

      {count > 1 && (
        <div className="absolute bottom-2.5 right-3 flex md:bottom-3.5 md:right-4">
          {Array.from({ length: count }, (_, i) => (
            <button key={i} onClick={() => setIndex(i)} aria-label={`Show slide ${i + 1}`} aria-current={i === slide} className="p-1">
              <span className={`block size-2 rounded-full md:size-2.5 ${i === slide ? 'bg-[#a32bff]' : 'bg-white/45'}`} />
            </button>
          ))}
        </div>
      )}
    </section>
  )
}
