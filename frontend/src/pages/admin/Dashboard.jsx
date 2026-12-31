import { Link } from 'react-router-dom'
import ErrorMessage from '../../components/ErrorMessage.jsx'
import Loading from '../../components/Loading.jsx'
import useApi from '../../hooks/useApi.js'
import { Bars, Head, Stat } from './ui.jsx'

export default function Dashboard() {
  const stats = useApi('/admin/stats')
  const series = useApi('/admin/series', { days: 14 })
  const s = stats.data

  return (
    <>
      <Head title="Dashboard" hint="The website at a glance." />
      {stats.loading && <Loading />}
      {stats.error && <ErrorMessage error={stats.error} onRetry={stats.reload} />}
      {s && (
        <>
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <Stat label="Users" value={s.users} hint={`${s.usersToday} new today`} />
            <Stat label="Videos" value={s.videos} hint={`${s.videosToday} new today`} />
            <Stat label="Views" value={s.views} hint={`${s.viewsToday} today`} />
            <Stat label="Comments" value={s.comments} />
            <Stat label="Playlists" value={s.playlists} />
            <Stat label="Active users" value={s.activeUsers} hint={`${s.blockedUsers} blocked`} />
            <Link to="/admin/reported" className="contents"><Stat label="Open reports" value={s.openReports} hint="Reported videos" /></Link>
            <Link to="/admin/tickets" className="contents"><Stat label="Open tickets" value={s.openTickets} hint={`${s.openMessages} contact messages`} /></Link>
          </div>
          <div className="mt-4 grid gap-3 md:grid-cols-2">
            <section className="card p-4">
              <h2 className="mb-3 text-sm font-bold">Views, last 14 days</h2>
              {series.data ? <Bars items={series.data.views} label="Views for each day" /> : <Loading />}
            </section>
            <section className="card p-4">
              <h2 className="mb-3 text-sm font-bold">New accounts, last 14 days</h2>
              {series.data ? <Bars items={series.data.signups} label="New accounts for each day" /> : <Loading />}
            </section>
          </div>
        </>
      )}
    </>
  )
}
