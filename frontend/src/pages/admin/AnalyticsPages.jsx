import { useState } from 'react'
import { Link } from 'react-router-dom'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorMessage from '../../components/ErrorMessage.jsx'
import Loading from '../../components/Loading.jsx'
import useApi from '../../hooks/useApi.js'
import { categoryLabel } from '../../utils/categories.js'
import { REPORT_REASONS } from '../../utils/reports.js'
import { Bars, Head, Pager, Rows, SearchBox, Stat } from './ui.jsx'
import { useList } from './hooks.jsx'

const RANGES = [7, 30, 90]

function Range({ days, onChange }) {
  return (
    <div className="flex gap-2" role="group" aria-label="Days">
      {RANGES.map((value) => <button key={value} onClick={() => onChange(value)} aria-pressed={days === value} className={`chip ${days === value ? 'chip-on' : ''}`}>{value} days</button>)}
    </div>
  )
}

export function Analytics() {
  const [days, setDays] = useState(30)
  const { data, error, loading, reload } = useApi('/admin/series', { days })
  const total = (items) => items.reduce((sum, item) => sum + item.count, 0)
  return (
    <>
      <Head title="Analytics" hint="Views, new videos and new accounts for each day."><Range days={days} onChange={setDays} /></Head>
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data && [['Views', 'views'], ['New videos', 'uploads'], ['New accounts', 'signups']].map(([title, key]) => (
        <section key={key} className="card mb-3 p-4">
          <div className="mb-3 flex items-baseline justify-between"><h2 className="text-sm font-bold">{title}</h2><span className="text-xs text-muted">{total(data[key])} in {days} days</span></div>
          <Bars items={data[key]} label={`${title} for each day`} />
        </section>
      ))}
    </>
  )
}

function ViewsList({ title, hint, initialDays, fixed }) {
  const list = useList()
  const [days, setDays] = useState(initialDays)
  const { data, error, loading, reload } = useApi('/admin/video-views', { days, query: list.query, page: list.page - 1 })
  const base = list.page - 1
  return (
    <>
      <Head title={title} hint={hint}>
        {!fixed && <Range days={days} onChange={(value) => { setDays(value); list.setPage(1) }} />}
        <SearchBox list={list} placeholder="Search title" />
      </Head>
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data?.items.length === 0 && <EmptyState title="No videos found" />}
      {data?.items.length > 0 && (
        <Rows>
          {data.items.map((video, index) => (
            <div key={video.id} className="flex items-center gap-3 p-3.5">
              <span className="w-7 shrink-0 text-center text-lg font-bold text-glow">{base * data.size + index + 1}</span>
              <div className="min-w-0 flex-1">
                <Link to={`/watch/${video.id}`} className="text-sm font-semibold wrap-anywhere">{video.title}</Link>
                <p className="text-xs text-muted">{video.uploaderName} · {categoryLabel(video.category)}</p>
              </div>
              <div className="text-right text-xs text-muted"><p className="text-sm font-bold text-fg">{video.rangeViews}</p>last {days} days<br />{video.totalViews} in all</div>
            </div>
          ))}
        </Rows>
      )}
      <Pager list={list} data={data} />
    </>
  )
}

export const VideoViews = () => <ViewsList title="Video Views" hint="Videos with the most views." initialDays={30} />
export const Trending = () => <ViewsList title="Trending Videos" hint="The videos people watched most in the last 7 days." initialDays={7} fixed />

export function ReportsSummary() {
  const { data, error, loading, reload } = useApi('/admin/report-stats')
  return (
    <>
      <Head title="Reports" hint="What people report, and how much is still open." />
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data && (
        <>
          <div className="grid grid-cols-3 gap-3">
            <Stat label="All reports" value={data.totals.all} />
            <Stat label="Open" value={data.totals.open} />
            <Stat label="Dismissed" value={data.totals.dismissed} />
          </div>
          <h2 className="mb-2 mt-5 text-sm font-bold">By reason</h2>
          {data.byReason.length === 0 ? <p className="text-sm text-muted">No reports yet.</p> : (
            <Rows>{data.byReason.map((item) => (
              <div key={item.reason} className="flex items-center gap-3 p-3.5 text-sm"><span className="flex-1">{REPORT_REASONS[item.reason] ?? item.reason}</span><span className="text-xs text-muted">{item.open} open</span><strong>{item.total}</strong></div>
            ))}</Rows>
          )}
          <h2 className="mb-2 mt-5 text-sm font-bold">Most reported videos (open)</h2>
          {data.topVideos.length === 0 ? <p className="text-sm text-muted">Nothing is waiting.</p> : (
            <Rows>{data.topVideos.map((video) => (
              <div key={video.id} className="flex items-center gap-3 p-3.5 text-sm"><Link to={`/watch/${video.id}`} className="min-w-0 flex-1 truncate font-semibold">{video.title}</Link><strong>{video.reports}</strong></div>
            ))}</Rows>
          )}
          <Link to="/admin/reported" className="btn btn-primary mt-5 inline-flex">Go to Reported Content</Link>
        </>
      )}
    </>
  )
}
