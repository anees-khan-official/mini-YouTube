import { Ban, ShieldCheck, ShieldOff, Trash2, UserCheck } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import api from '../../api/client.js'
import { useAuth } from '../../auth/useAuth.js'
import Avatar from '../../components/Avatar.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorMessage from '../../components/ErrorMessage.jsx'
import Loading from '../../components/Loading.jsx'
import useApi from '../../hooks/useApi.js'
import { formatAge, formatCount, formatDate } from '../../utils/format.js'
import { Badge, Head, Pager, Rows, SearchBox } from './ui.jsx'
import { send, useAction, useList } from './hooks.jsx'

const TITLES = {
  all: ['All Users', 'Everybody with an account.'],
  active: ['Active Users', 'Accounts that signed in during the last 30 days.'],
  blocked: ['Blocked Users', 'These accounts cannot sign in.'],
}

function UserRow({ person, me, onChange }) {
  const action = useAction(onChange)
  const own = person.id === me.id
  const admin = person.role === 'ADMIN'
  return (
    <div className="flex flex-wrap items-center gap-3 p-4">
      <Avatar name={person.name} size="sm" />
      <div className="min-w-0 flex-1">
        <p className="flex flex-wrap items-center gap-2 text-sm font-semibold">
          <Link to={`/channel/${person.id}`} className="wrap-anywhere">{person.name}</Link>
          {admin && <Badge tone="brand">ADMIN</Badge>}
          {person.blocked && <Badge tone="bad">Blocked</Badge>}
        </p>
        <p className="truncate text-xs text-muted">{person.email}</p>
        <p className="text-xs text-muted">
          {formatCount(person.videos, 'video')} · joined {formatDate(person.createdAt)} · {person.lastLoginAt ? `last seen ${formatAge(person.lastLoginAt)}` : 'never signed in'}
        </p>
      </div>
      {!own && !admin && (
        <div className="flex w-full gap-2 sm:w-auto">
          <button className="btn btn-ghost btn-sm" disabled={action.busy} onClick={() => action.run(send('put', `/admin/users/${person.id}/blocked`, { blocked: !person.blocked }), person.blocked ? null : `Block ${person.name}? They are signed out at once and cannot sign in.`)}>
            {person.blocked ? <><UserCheck className="size-3.5" />Unblock</> : <><Ban className="size-3.5" />Block</>}
          </button>
          <button className="btn btn-ghost btn-sm text-red-500!" disabled={action.busy} onClick={() => action.run(send('delete', `/admin/users/${person.id}`), `Delete ${person.name} with all the videos and comments? This cannot be undone.`)}><Trash2 className="size-3.5" />Delete</button>
        </div>
      )}
      {action.error && <div className="w-full">{action.view}</div>}
    </div>
  )
}

function UserList({ filter }) {
  const { user } = useAuth()
  const list = useList()
  const { data, error, loading, reload } = useApi('/admin/users', { filter, query: list.query, page: list.page - 1 })
  const [title, hint] = TITLES[filter]
  return (
    <>
      <Head title={title} hint={data ? `${hint} ${formatCount(data.totalItems, 'account')}.` : hint}>
        <SearchBox list={list} placeholder="Search name or email" />
      </Head>
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data?.items.length === 0 && <EmptyState title="No users found" />}
      {data?.items.length > 0 && <Rows>{data.items.map((person) => <UserRow key={person.id} person={person} me={user} onChange={reload} />)}</Rows>}
      <Pager list={list} data={data} />
    </>
  )
}

export const AllUsers = () => <UserList filter="all" />
export const ActiveUsers = () => <UserList filter="active" />
export const BlockedUsers = () => <UserList filter="blocked" />

// [name, key]: the rows of the table. Who may do what is decided on the server, which also
// gives the current value of every switch (GET /admin/permissions); nothing is decided here.
const PERMISSIONS = [
  ['Watch videos, search and read comments', 'WATCH'],
  ['Like and subscribe', 'LIKE'],
  ['Comment on videos', 'COMMENT'],
  ['Make playlists', 'PLAYLIST'],
  ['Upload and edit own videos', 'UPLOAD'],
  ['Report a video, send feedback', 'REPORT'],
  ['Edit or delete any video, comment or playlist', 'MODERATE'],
  ['Block and delete users', 'USERS'],
  ['Edit the website texts, FAQs and announcements', 'SITE'],
  ['See the dashboard, reports and activity logs', 'VIEW'],
]
const POWERS = ['MODERATE', 'USERS', 'SITE', 'VIEW']
const ROLES = [['GUEST', 'Guest'], ['USER', 'User'], ['ADMIN', 'Admin']]

/** A small on/off switch for one cell of the table. */
function Switch({ label, on, busy, onChange }) {
  return (
    <button type="button" role="switch" aria-checked={on} aria-label={label} disabled={busy} onClick={() => onChange(!on)} className={`inline-flex h-6 w-10.5 items-center rounded-full p-0.75 transition ${on ? 'bg-accent' : 'bg-line'} disabled:opacity-60`}>
      <span className={`size-4.5 rounded-full bg-white shadow transition ${on ? 'translate-x-4' : ''}`} />
    </button>
  )
}

export function Roles() {
  const { user } = useAuth()
  const permissions = useApi('/admin/permissions')
  const [changed, setChanged] = useState(null) // the table the server answered to our last switch
  const table = changed ?? permissions.data
  const switchAction = useAction()
  const change = (key, value, name) => {
    // an admin power for guests means anybody who opens the website has it
    if (value && key.endsWith('.GUEST') && POWERS.includes(key.split('.')[0])
      && !window.confirm(`"${name}" for guests: anybody who opens the website, without signing in, gets this power. Switch it on?`)) return Promise.resolve()
    return switchAction.run(async () => {
      const { data } = await api.put(`/admin/permissions/${key}`, { allowed: value })
      setChanged(data)
    })
  }
  const list = useList()
  const admins = useApi('/admin/users', { filter: 'admins' })
  const found = useApi('/admin/users', { filter: 'all', query: list.query, page: 0 })
  const action = useAction(() => { admins.reload(); found.reload() })
  const setRole = (person, role) => action.run(send('put', `/admin/users/${person.id}/role`, { role }),
    role === 'ADMIN' ? `Make ${person.name} an admin? They can change everything on the website.` : `Remove the admin rights of ${person.name}?`)

  const row = (person) => (
    <div key={person.id} className="flex items-center gap-3 p-3.5">
      <Avatar name={person.name} size="sm" />
      <div className="min-w-0 flex-1"><p className="truncate text-sm font-semibold">{person.name}</p><p className="truncate text-xs text-muted">{person.email}</p></div>
      {person.id !== user.id && (person.role === 'ADMIN'
        ? <button className="btn btn-ghost btn-sm" disabled={action.busy} onClick={() => setRole(person, 'USER')}><ShieldOff className="size-3.5" />Remove admin</button>
        : <button className="btn btn-ghost btn-sm" disabled={action.busy || person.blocked} onClick={() => setRole(person, 'ADMIN')}><ShieldCheck className="size-3.5" />Make admin</button>)}
    </div>
  )

  return (
    <>
      <Head title="Roles & Permissions" hint="Switch what each role may do. It works at once, for everyone." />
      {permissions.error && <ErrorMessage error={permissions.error} onRetry={permissions.reload} />}
      {!table && permissions.loading && <Loading />}
      {table && <div className="card mb-5 overflow-hidden">
        <table className="w-full text-[13px] sm:text-sm">
          <thead><tr className="border-b border-line text-left text-xs text-muted"><th className="p-2.5 font-semibold sm:p-3">Permission</th><th className="w-12 p-1 text-center font-semibold sm:w-auto sm:p-3">Guest</th><th className="w-12 p-1 text-center font-semibold sm:w-auto sm:p-3">User</th><th className="w-12 p-1 text-center font-semibold sm:w-auto sm:p-3">Admin</th></tr></thead>
          <tbody>
            {PERMISSIONS.map(([name, key]) => (
              <tr key={key} className="border-b border-line last:border-0">
                <td className="p-2.5 sm:p-3">{name}</td>
                {ROLES.map(([role, roleName]) => {
                  const on = table[`${key}.${role}`] === true
                  return (
                    <td key={role} className="p-1 text-center sm:p-3">
                      <Switch label={`${name}: ${roleName}`} on={on} busy={switchAction.busy} onChange={(value) => change(`${key}.${role}`, value, name)} />
                    </td>
                  )
                })}
              </tr>
            ))}
          </tbody>
        </table>
      </div>}
      <p className="mb-5 mt-3 text-xs text-muted">A guest is a visitor who did not sign in: when you switch on more than watching for guests, each visitor gets a temporary guest account on its own. The last four rows decide who gets those pages of the admin panel. Making someone an admin and changing this table stay with the admins, so they can always switch things back.</p>
      {switchAction.view}
      {action.view}
      <h2 className="mb-2 text-sm font-bold">Admins</h2>
      {admins.error && <ErrorMessage error={admins.error} onRetry={admins.reload} />}
      {admins.loading ? <Loading /> : <Rows>{admins.data?.items.map(row)}</Rows>}
      <div className="mb-2 mt-6 flex flex-wrap items-center gap-3"><h2 className="flex-1 text-sm font-bold">Make someone an admin</h2><SearchBox list={list} placeholder="Search name or email" /></div>
      {list.query && (found.loading ? <Loading /> : found.data?.items.length === 0 ? <p className="text-sm text-muted">Nobody found.</p> : <Rows>{found.data?.items.map(row)}</Rows>)}
    </>
  )
}
