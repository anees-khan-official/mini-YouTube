import { Eye, EyeOff, Megaphone, Send, Trash2 } from 'lucide-react'
import { useState } from 'react'
import api from '../../api/client.js'
import { useAuth } from '../../auth/useAuth.js'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorMessage from '../../components/ErrorMessage.jsx'
import Loading from '../../components/Loading.jsx'
import { GeneralEditor } from '../../components/SiteContentEditor.jsx'
import Toggle from '../../components/Toggle.jsx'
import useApi from '../../hooks/useApi.js'
import { useSite } from '../../site/useSite.js'
import { formatAge } from '../../utils/format.js'
import Account from '../settings/Account.jsx'
import Profile from '../settings/Profile.jsx'
import { Badge, Head, Pager, Rows } from './ui.jsx'
import { send, useAction, useList } from './hooks.jsx'

function Posts({ kind, title, hint, button, empty }) {
  const { data, error, loading, reload } = useApi('/admin/announcements', { kind })
  const action = useAction(reload)
  const [form, setForm] = useState({ title: '', message: '' })

  async function post(event) {
    event.preventDefault()
    await action.run(async () => {
      await api.post('/admin/announcements', { kind, ...form })
      setForm({ title: '', message: '' })
    })
  }

  return (
    <>
      <Head title={title} hint={hint} />
      <form onSubmit={post} className="card mb-5 flex flex-col gap-3 p-4">
        <label className="field">Title<input className="input" required maxLength={100} value={form.title} onChange={(event) => setForm({ ...form, title: event.target.value })} /></label>
        <label className="field">Message<textarea className="input min-h-20" required maxLength={500} value={form.message} onChange={(event) => setForm({ ...form, message: event.target.value })} /></label>
        <button className="btn btn-primary self-start" disabled={action.busy}><Send className="size-4" />{button}</button>
      </form>
      {action.view}
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data?.length === 0 && <EmptyState icon={Megaphone} title={empty} />}
      {data?.length > 0 && (
        <Rows>
          {data.map((item) => (
            <div key={item.id} className="flex flex-wrap items-start gap-3 p-4">
              <div className="min-w-0 flex-1">
                <p className="flex items-center gap-2 text-sm font-semibold wrap-anywhere">{item.title}<Badge tone={item.active ? 'good' : 'plain'}>{item.active ? 'Shown' : 'Hidden'}</Badge></p>
                <p className="mt-1 text-sm text-muted wrap-anywhere">{item.message}</p>
                <p className="mt-1 text-xs text-muted">{formatAge(item.createdAt)}</p>
              </div>
              <div className="flex gap-2">
                <button className="btn btn-ghost btn-sm" disabled={action.busy} onClick={() => action.run(send('put', `/admin/announcements/${item.id}/active`, { active: !item.active }))}>
                  {item.active ? <><EyeOff className="size-3.5" />Hide</> : <><Eye className="size-3.5" />Show</>}
                </button>
                <button className="btn btn-ghost btn-sm text-red-500!" disabled={action.busy} onClick={() => action.run(send('delete', `/admin/announcements/${item.id}`), 'Delete it?')}><Trash2 className="size-3.5" />Delete</button>
              </div>
            </div>
          ))}
        </Rows>
      )}
    </>
  )
}

export const Announcements = () => <Posts key="a" kind="ANNOUNCEMENT" title="Announcements" hint="A banner on top of every page, until you hide it. Up to three are shown." button="Post announcement" empty="No announcements yet" />
export const Notifications = () => <Posts key="n" kind="NOTIFICATION" title="Notifications" hint="A message in the bell of everyone, until you hide it." button="Send notification" empty="No notifications yet" />

function Switches() {
  const { saved, setSaved } = useSite()
  const settings = { registrationOpen: saved?.settings?.registrationOpen ?? true, uploadsOpen: saved?.settings?.uploadsOpen ?? true }
  const action = useAction()
  const change = (patch) => action.run(async () => {
    const { data } = await api.put('/admin/site-content', { ...saved, settings: { ...saved?.settings, ...settings, ...patch } })
    setSaved(data)
  })
  return (
    <section className="card mb-4 p-4 sm:p-5">
      <h2 className="text-[15px] font-bold">Switches</h2>
      <p className="mt-0.5 text-xs text-muted">They work at once, no Save needed.</p>
      <div className="mt-2 divide-y divide-line">
        <Toggle label="New accounts" hint="Off: nobody can register. People who have an account can still sign in." checked={settings.registrationOpen} disabled={action.busy} onChange={(registrationOpen) => change({ registrationOpen })} />
        <Toggle label="Uploads" hint="Off: nobody can upload a new video." checked={settings.uploadsOpen} disabled={action.busy} onChange={(uploadsOpen) => change({ uploadsOpen })} />
      </div>
      {action.view}
    </section>
  )
}

export function Website() {
  return (
    <>
      <Head title="Website Settings" hint="The name, the home banner and the switches of the website." />
      <Switches />
      <GeneralEditor />
    </>
  )
}

export function Logs() {
  const list = useList()
  const { data, error, loading, reload } = useApi('/admin/logs', { page: list.page - 1 })
  return (
    <>
      <Head title="Activity Logs" hint="What the admins did, newest first." />
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data?.items.length === 0 && <EmptyState title="Nothing yet" />}
      {data?.items.length > 0 && (
        <Rows>
          {data.items.map((item) => (
            <div key={item.id} className="p-3.5 text-sm">
              <p><strong>{item.action}</strong> <span className="text-muted">by {item.adminName} · {formatAge(item.createdAt)}</span></p>
              {item.detail && <p className="mt-0.5 text-xs text-muted wrap-anywhere">{item.detail}</p>}
            </div>
          ))}
        </Rows>
      )}
      <Pager list={list} data={data} />
    </>
  )
}

export function AdminProfile() {
  const { user } = useAuth()
  return (
    <>
      <Head title="Admin Profile" hint={`Signed in as ${user.email}`} />
      <Profile />
      <Account />
    </>
  )
}
