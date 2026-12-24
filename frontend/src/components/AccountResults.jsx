import { Link } from 'react-router-dom'
import useApi from '../hooks/useApi.js'
import { formatCount } from '../utils/format.js'
import Avatar from './Avatar.jsx'
import ErrorMessage from './ErrorMessage.jsx'

/** Accounts whose name matches the search. Hidden when there are none. */
export default function AccountResults({ query }) {
  const { data, error, reload } = useApi('/users/search', { query, size: 6 })

  if (error) return <ErrorMessage error={error} onRetry={reload} />
  if (!data?.items.length) return null
  return (
    <section className="mb-8">
      <h2 className="mb-3 text-xs font-bold uppercase tracking-wider text-muted">Accounts</h2>
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
        {data.items.map((account) => (
          <Link key={account.id} to={`/channel/${account.id}`} className="card flex items-center gap-3.5 p-3.5 transition hover:border-accent">
            <Avatar name={account.name} src={account.avatarUrl} size="md" />
            <span className="min-w-0">
              <strong className="block truncate text-sm">{account.name}</strong>
              <span className="text-xs text-muted">{formatCount(account.videoCount, 'video')}</span>
            </span>
          </Link>
        ))}
      </div>
    </section>
  )
}
