import { useEffect, useRef, useState } from 'react'
import Thumbnail from './Thumbnail.jsx'

const SECONDS = 5

/** Shown on a finished video; starts the next one unless cancelled. */
export default function UpNext({ video, onPlay, onCancel }) {
  const [left, setLeft] = useState(SECONDS)
  const play = useRef(onPlay)

  useEffect(() => {
    play.current = onPlay
  })

  useEffect(() => {
    const timer = setTimeout(() => (left > 1 ? setLeft(left - 1) : play.current()), 1000)
    return () => clearTimeout(timer)
  }, [left])

  return (
    <div role="group" aria-label="Up next" className="absolute inset-0 flex flex-col items-center justify-center gap-2 bg-black/60 p-3 text-center backdrop-blur-xl sm:gap-3">
      <p className="text-xs font-semibold text-white/70 sm:text-sm">Up next in {left}</p>
      <Thumbnail video={video} className="w-52 max-sm:hidden" />
      <p className="line-clamp-2 max-w-100 text-sm font-semibold wrap-anywhere sm:text-base">{video.title}</p>
      <p className="text-xs text-white/70 max-sm:hidden">{video.uploaderName}</p>
      <div className="mt-1 flex gap-3">
        <button className="btn btn-sm bg-white/15 text-white hover:bg-white/25 sm:h-10 sm:px-5 sm:text-sm" onClick={onCancel}>Cancel</button>
        <button className="btn btn-primary btn-sm sm:h-10 sm:px-5 sm:text-sm" onClick={onPlay}>Play now</button>
      </div>
    </div>
  )
}
