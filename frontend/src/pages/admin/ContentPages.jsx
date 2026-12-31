import { Pencil, Save, Trash2, X } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import api from '../../api/client.js'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorMessage from '../../components/ErrorMessage.jsx'
import Loading from '../../components/Loading.jsx'
import Toggle from '../../components/Toggle.jsx'
import useApi from '../../hooks/useApi.js'
import { useSite } from '../../site/useSite.js'
import { CATEGORIES } from '../../utils/categories.js'
import { formatAge, formatCount, formatDate } from '../../utils/format.js'
import { Badge, Head, Pager, Rows, SearchBox } from './ui.jsx'
import { send, useAction, useList } from './hooks.jsx'

function Status({ loading, error, reload, empty, data }) {
  return (
    <>
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data && data.items.length === 0 && <EmptyState title={empty} />}
    </>
  )
}

function VideoRow({ video, onChange }) {
  const [editing, setEditing] = useState(false)
  const [draft, setDraft] = useState(null)
  const action = useAction(() => { setEditing(false); onChange() })

  function edit() {
    setDraft({ title: video.title, description: video.description ?? '', category: video.category })
    setEditing(true)
  }

  return (
    <div className="p-4">
      {editing ? (
        <form className="flex flex-col gap-3" onSubmit={(event) => { event.preventDefault(); action.run(send('put', `/admin/videos/${video.id}`, draft)) }}>
          <label className="field">Title<input className="input" value={draft.title} maxLength={255} required onChange={(event) => setDraft({ ...draft, title: event.target.value })} /></label>
          <label className="field">Description<textarea className="input min-h-20" value={draft.description} maxLength={5000} onChange={(event) => setDraft({ ...draft, description: event.target.value })} /></label>
          <label className="field">Category
            <select className="input" value={draft.category} onChange={(event) => setDraft({ ...draft, category: event.target.value })}>
              {CATEGORIES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
          </label>
          {action.view}
          <div className="flex gap-2">
            <button className="btn btn-primary btn-sm" disabled={action.busy}><Save className="size-3.5" />Save</button>
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(false)}><X className="size-3.5" />Cancel</button>
          </div>
        </form>
      ) : (
        <div className="flex flex-wrap items-center gap-3">
          <div className="min-w-0 flex-1">
            <Link to={`/watch/${video.id}`} className="text-sm font-semibold wrap-anywhere">{video.title}</Link>
            <p className="mt-0.5 text-xs text-muted">
              by <Link to={`/channel/${video.uploaderId}`}>{video.uploaderName}</Link> · {formatCount(video.views, 'view')} · {formatDate(video.createdAt)}
            </p>
            <div className="mt-1.5 flex gap-1.5"><Badge>{CATEGORIES.find(([value]) => value === video.category)?.[1] ?? video.category}</Badge>{video.status !== 'READY' && <Badge tone="warn">{video.status}</Badge>}</div>
          </div>
          <div className="flex w-full gap-2 sm:w-auto">
            <button className="btn btn-ghost btn-sm" onClick={edit}><Pencil className="size-3.5" />Edit</button>
            <button className="btn btn-ghost btn-sm text-red-500!" disabled={action.busy} onClick={() => action.run(send('delete', `/admin/videos/${video.id}`), `Delete "${video.title}"? This cannot be undone.`)}><Trash2 className="size-3.5" />Delete</button>
          </div>
          {action.error && <div className="w-full">{action.view}</div>}
        </div>
      )}
    </div>
  )
}

export function Videos() {
  const list = useList()
  const [category, setCategory] = useState('')
  const { data, error, loading, reload } = useApi('/admin/videos', { query: list.query, category, page: list.page - 1 })
  return (
    <>
      <Head title="Video Management" hint="Edit or remove any video.">
        <select className="input w-auto" aria-label="Category" value={category} onChange={(event) => { setCategory(event.target.value); list.setPage(1) }}>
          <option value="">All categories</option>
          {CATEGORIES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </select>
        <SearchBox list={list} placeholder="Search title or creator" />
      </Head>
      <Status loading={loading} error={error} reload={reload} data={data} empty="No videos found" />
      {data?.items.length > 0 && <Rows>{data.items.map((video) => <VideoRow key={video.id} video={video} onChange={reload} />)}</Rows>}
      <Pager list={list} data={data} />
    </>
  )
}

export function Comments() {
  const list = useList()
  const { data, error, loading, reload } = useApi('/admin/comments', { query: list.query, page: list.page - 1 })
  const action = useAction(reload)
  return (
    <>
      <Head title="Comments Management" hint="Remove comments that do not belong.">
        <SearchBox list={list} placeholder="Search comment or name" />
      </Head>
      {action.view}
      <Status loading={loading} error={error} reload={reload} data={data} empty="No comments found" />
      {data?.items.length > 0 && (
        <Rows>
          {data.items.map((comment) => (
            <div key={comment.id} className="flex items-start gap-3 p-4">
              <div className="min-w-0 flex-1">
                <p className="text-sm wrap-anywhere">{comment.body}</p>
                <p className="mt-1 text-xs text-muted">
                  <Link to={`/channel/${comment.userId}`} className="font-semibold">{comment.userName}</Link> on <Link to={`/watch/${comment.videoId}`}>{comment.videoTitle}</Link> · {formatAge(comment.createdAt)}
                  {comment.parentId && ' · reply'}
                </p>
              </div>
              <button className="btn btn-ghost btn-sm text-red-500!" disabled={action.busy} onClick={() => action.run(send('delete', `/admin/comments/${comment.id}`), 'Delete this comment?')}><Trash2 className="size-3.5" />Delete</button>
            </div>
          ))}
        </Rows>
      )}
      <Pager list={list} data={data} />
    </>
  )
}

export function Playlists() {
  const list = useList()
  const { data, error, loading, reload } = useApi('/admin/playlists', { query: list.query, page: list.page - 1 })
  const action = useAction(reload)
  return (
    <>
      <Head title="Playlist Management" hint="All playlists of all users.">
        <SearchBox list={list} placeholder="Search playlist or owner" />
      </Head>
      {action.view}
      <Status loading={loading} error={error} reload={reload} data={data} empty="No playlists found" />
      {data?.items.length > 0 && (
        <Rows>
          {data.items.map((playlist) => (
            <div key={playlist.id} className="flex items-center gap-3 p-4">
              <div className="min-w-0 flex-1">
                <p className="text-sm font-semibold wrap-anywhere">{playlist.name}</p>
                <p className="mt-0.5 text-xs text-muted">by {playlist.ownerName} · {formatCount(playlist.videos, 'video')} · {formatDate(playlist.createdAt)}</p>
              </div>
              <button className="btn btn-ghost btn-sm text-red-500!" disabled={action.busy} onClick={() => action.run(send('delete', `/admin/playlists/${playlist.id}`), `Delete the playlist "${playlist.name}"?`)}><Trash2 className="size-3.5" />Delete</button>
            </div>
          ))}
        </Rows>
      )}
      <Pager list={list} data={data} />
    </>
  )
}

/** Category Management: how many videos each holds, a new name, or hidden from the chips and the upload form. */
export function Categories() {
  const { saved, setSaved } = useSite()
  const counts = useApi('/admin/categories')
  const [draft, setDraft] = useState(() => Object.fromEntries((saved?.categories ?? []).map((item) => [item.value, { label: item.label ?? '', hidden: item.hidden }])))
  const [state, setState] = useState({})
  const set = (value, patch) => { setDraft({ ...draft, [value]: { label: '', hidden: false, ...draft[value], ...patch } }); setState({}) }
  const countOf = (value) => counts.data?.find((item) => item.value === value)?.videos ?? 0

  async function save() {
    setState({ busy: true })
    const categories = Object.entries(draft)
      .filter(([, item]) => item.label.trim() || item.hidden)
      .map(([value, item]) => ({ value, label: item.label.trim() || null, hidden: item.hidden }))
    try {
      const { data } = await api.put('/admin/site-content', { ...saved, categories: categories.length ? categories : null })
      setSaved(data)
      setState({ done: 'Saved. Everyone sees it when they open or come back to the page.' })
    } catch (error) {
      setState({ error })
    }
  }

  return (
    <>
      <Head title="Category Management" hint="Give a category another name, or hide it. Videos in a hidden category stay on the website." />
      {counts.loading && <Loading />}
      {counts.error && <ErrorMessage error={counts.error} onRetry={counts.reload} />}
      <Rows>
        {CATEGORIES.map(([value, label, Icon]) => (
          <div key={value} className="flex flex-wrap items-center gap-x-3 gap-y-2 p-3.5">
            <Icon className="size-5 shrink-0 text-glow" />
            <div className="min-w-0 flex-1 sm:w-36 sm:flex-none"><p className="text-sm font-semibold">{label}</p><p className="text-xs text-muted">{formatCount(countOf(value), 'video')}</p></div>
            <input className="input order-last w-full min-w-0 sm:order-none sm:w-auto sm:flex-1" aria-label={`New name for ${label}`} placeholder={label} maxLength={40} value={draft[value]?.label ?? ''} onChange={(event) => set(value, { label: event.target.value })} />
            <div className="w-28 shrink-0 sm:w-36"><Toggle label={draft[value]?.hidden ? 'Hidden' : 'Shown'} checked={!draft[value]?.hidden} onChange={(shown) => set(value, { hidden: !shown })} /></div>
          </div>
        ))}
      </Rows>
      <div className="mt-4 flex flex-wrap items-center gap-3">
        <button className="btn btn-primary" onClick={save} disabled={state.busy}><Save className="size-4" />{state.busy ? 'Saving…' : 'Save changes'}</button>
        {state.done && <p role="status" className="text-sm font-semibold text-emerald-500">{state.done}</p>}
        {state.error && <ErrorMessage error={state.error} />}
      </div>
    </>
  )
}
