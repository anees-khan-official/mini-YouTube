import { ChartColumn, Lock } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import useApi from '../hooks/useApi.js'
import { formatCount, formatViews } from '../utils/format.js'
import ErrorMessage from './ErrorMessage.jsx'
import Loading from './Loading.jsx'
import Thumbnail from './Thumbnail.jsx'

const zone = Intl.DateTimeFormat().resolvedOptions().timeZone

// "2026-12-24" is a day in the viewer's zone, not midnight UTC
const toDate = (text) => new Date(`${text}T00:00:00`)
const weekday = (date) => toDate(date).toLocaleDateString('en', { weekday: 'short' })
const fullDay = (date) => toDate(date).toLocaleDateString('en', { weekday: 'short', day: 'numeric', month: 'short' })
const dayMonth = (date) => toDate(date).toLocaleDateString('en', { day: 'numeric', month: 'short' })
const short = (value) => value.toLocaleString('en', { notation: 'compact' })

const RANGES = [7, 30]

// checked together for colour blindness and contrast on both themes
const SERIES = [
  { key: 'views', label: 'Views', word: 'view', colour: 'bg-glow' },
  { key: 'likes', label: 'Likes', word: 'like', colour: 'bg-[#d97706]' },
]

/** The first round number at or above the largest bar, even so that half of it is whole. */
function scaleTop(largest) {
  const value = Math.max(largest, 2)
  const power = 10 ** Math.floor(Math.log10(value))
  return [1, 2, 4, 6, 8, 10].map((step) => step * power).find((top) => top >= value && top % 2 === 0)
}

function Stat({ label, value }) {
  return (
    <div className="rounded-xl border border-line bg-bg/50 px-3.5 py-3">
      <dt className="text-xs text-muted">{label}</dt>
      <dd className="mt-0.5 text-2xl font-bold">{value.toLocaleString('en')}</dd>
    </div>
  )
}

/** Two bars a day, for a week or a month. A day's numbers show on hover, tap or focus. */
function DayChart({ days }) {
  const top = scaleTop(Math.max(...days.flatMap((day) => [day.views, day.likes])))
  const last = days.length - 1
  const percent = (value) => `${(value / top) * 100}%`
  const month = days.length > 7 // thin bars and a date every seventh day
  // a tooltip near an edge opens inwards
  const side = (index) => (index < last / 4 ? 'left-0' : index > (last * 3) / 4 ? 'right-0' : 'left-1/2 -translate-x-1/2')

  return (
    <div className="mt-4">
      <div className="flex gap-2">
        <div aria-hidden="true" className="flex h-40 w-8 shrink-0 flex-col justify-between text-right text-[11px] leading-none text-muted tabular-nums">
          {[top, top / 2, 0].map((tick) => <span key={tick} className="h-0 -translate-y-1.5">{short(tick)}</span>)}
        </div>
        <div className="relative h-40 flex-1">
          <div aria-hidden="true" className="absolute inset-0 flex flex-col justify-between">
            <span className="border-t border-line" />
            <span className="border-t border-line" />
            <span className="border-t border-muted/50" />
          </div>
          <div className="absolute inset-0 flex">
            {days.map((day, index) => {
              const { date, views, likes } = day
              const tallest = percent(Math.max(views, likes))
              return (
                <button key={date} type="button" onClick={(event) => event.currentTarget.focus()} aria-label={`${fullDay(date)}: ${formatViews(views)}, ${formatCount(likes, 'like')}`} className={`group relative flex h-full min-w-0 flex-1 cursor-default justify-center hover:bg-surface2/50 focus-visible:bg-surface2/50 ${month ? 'gap-px px-px' : 'gap-0.5 rounded-lg px-0.5'}`}>
                  {SERIES.map(({ key, colour }) => (
                    <span key={key} className="flex h-full w-full max-w-4 items-end">
                      <span data-series={key} className={`block w-full group-hover:brightness-125 ${month ? 'rounded-t-[2px]' : 'rounded-t-[4px]'} ${colour}`} style={{ height: percent(day[key]), minHeight: day[key] ? 2 : 0 }} />
                    </span>
                  ))}
                  <span aria-hidden="true" className={`pointer-events-none absolute z-10 mb-1.5 hidden whitespace-nowrap rounded-lg border border-line bg-surface2 px-2.5 py-1.5 text-left shadow-card group-hover:block group-focus:block ${side(index)}`} style={{ bottom: tallest }}>
                    {SERIES.map(({ key, word, colour }) => (
                      <span key={key} className="flex items-center gap-1.5 text-[13px] font-semibold"><span className={`size-2 rounded-sm ${colour}`} />{formatCount(day[key], word)}</span>
                    ))}
                    <span className="text-[11px] text-muted">{fullDay(date)}</span>
                  </span>
                </button>
              )
            })}
          </div>
        </div>
      </div>
      <div aria-hidden="true" className="mt-1.5 flex h-4 pl-10 text-[11px] text-muted">
        {days.map(({ date }, index) => {
          const label = index === last ? 'Today' : !month ? weekday(date) : (last - index) % 7 === 0 ? dayMonth(date) : null
          return (
            <span key={date} className="relative min-w-0 flex-1">
              {label && <span className={`absolute whitespace-nowrap ${month && index === last ? 'right-0' : 'left-1/2 -translate-x-1/2'}`}>{label}</span>}
            </span>
          )
        })}
      </div>
    </div>
  )
}

/** The most watched videos of the chosen days; the bar compares their views. */
function TopVideos({ videos, range }) {
  const most = Math.max(...videos.map((video) => video.views), 1)

  return (
    <div className="mt-6 border-t border-line pt-4">
      <h3 className="text-sm font-semibold">Top videos <span className="font-normal text-muted">· last {range} days</span></h3>
      {videos.length === 0 && <p className="mt-2 text-xs text-muted">Nobody has watched a video yet.</p>}
      <ol className="mt-3 flex flex-col gap-3">
        {videos.map((video, index) => (
          <li key={video.id} className="flex items-center gap-3">
            <span aria-hidden="true" className="w-4 text-center text-xs font-bold text-muted">{index + 1}</span>
            <Link to={`/watch/${video.id}`} tabIndex={-1} aria-hidden="true" className="group w-24 shrink-0">
              <Thumbnail video={video} />
            </Link>
            <span className="min-w-0 flex-1">
              <Link to={`/watch/${video.id}`} className="line-clamp-1 text-sm font-semibold wrap-anywhere">{video.title}</Link>
              <span className="block text-xs text-muted">
                <strong className="text-fg">{formatViews(video.views)}</strong> · {video.totalViews.toLocaleString('en')} in total · {formatCount(video.likes, 'like')}
              </span>
              <span aria-hidden="true" className="mt-1 block h-1 rounded-full bg-surface2">
                <span className="block h-full rounded-full bg-glow" style={{ width: `${(video.views / most) * 100}%` }} />
              </span>
            </span>
          </li>
        ))}
      </ol>
    </div>
  )
}

/** Shown on your own channel only. */
export default function ChannelAnalytics() {
  const [range, setRange] = useState(RANGES[0])
  const answer = useApi('/me/analytics', { zone, days: range })
  const { error, loading, reload } = answer
  // the old numbers stay, faded, until the other range has arrived
  const [kept, setKept] = useState()
  if (answer.data && answer.data !== kept) setKept(answer.data)
  const data = answer.data ?? (loading ? kept : undefined)
  const total = (key) => data.days.reduce((sum, day) => sum + day[key], 0)

  return (
    <section aria-labelledby="analytics-title" className="card mb-7 p-4 sm:p-5">
      <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1">
        <h2 id="analytics-title" className="flex items-center gap-2 text-base font-bold"><ChartColumn className="size-5 text-glow" />Channel analytics</h2>
        <p className="flex items-center gap-1.5 text-xs text-muted"><Lock className="size-3.5" />Only you can see this</p>
      </div>
      <div role="group" aria-label="Days shown" className="mt-3 flex gap-2">
        {RANGES.map((days) => (
          <button key={days} onClick={() => setRange(days)} aria-pressed={range === days} className={`chip h-8! ${range === days ? 'chip-on' : ''}`}>{days} days</button>
        ))}
      </div>
      {loading && !data && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data && (
        <div className={loading ? 'opacity-60' : ''}>
          <dl className="mt-4 grid grid-cols-2 gap-2 sm:grid-cols-4 sm:gap-3">
            <Stat label="Total views" value={data.totalViews} />
            <Stat label="Total likes" value={data.totalLikes} />
            <Stat label="Subscribers" value={data.totalSubscribers} />
            <Stat label="Videos" value={data.videoCount} />
          </dl>
          <div className="mt-5 flex flex-wrap items-center justify-between gap-x-4 gap-y-1.5">
            <h3 className="text-sm font-semibold">Last {data.days.length} days <span className="font-normal text-muted">· {formatViews(total('views'))}, {formatCount(total('likes'), 'like')}</span></h3>
            <ul className="flex gap-3.5 text-xs text-muted">
              {SERIES.map(({ key, label, colour }) => <li key={key} className="flex items-center gap-1.5"><span aria-hidden="true" className={`size-2.5 rounded-sm ${colour}`} />{label}</li>)}
            </ul>
          </div>
          <DayChart days={data.days} />
          {total('views') + total('likes') === 0 && <p className="mt-2 text-center text-xs text-muted">No views or likes in the last {data.days.length} days yet.</p>}
          <details className="mt-3 text-xs">
            <summary className="w-fit cursor-pointer font-semibold text-glow">Show as table</summary>
            <table className="mt-2 w-full max-w-80 tabular-nums">
              <thead className="text-muted"><tr><th className="py-1 text-left font-medium">Day</th><th className="py-1 text-right font-medium">Views</th><th className="py-1 text-right font-medium">Likes</th></tr></thead>
              <tbody>
                {data.days.map(({ date, views, likes }) => <tr key={date} className="border-t border-line"><td className="py-1">{fullDay(date)}</td><td className="py-1 text-right">{views.toLocaleString('en')}</td><td className="py-1 text-right">{likes.toLocaleString('en')}</td></tr>)}
              </tbody>
            </table>
          </details>
          <TopVideos videos={data.topVideos} range={data.days.length} />
        </div>
      )}
    </section>
  )
}
