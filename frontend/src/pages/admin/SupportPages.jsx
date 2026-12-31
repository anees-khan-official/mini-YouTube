import { Check, RotateCcw, Save, Trash2 } from 'lucide-react'
import { useState } from 'react'
import api from '../../api/client.js'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorMessage from '../../components/ErrorMessage.jsx'
import Loading from '../../components/Loading.jsx'
import { HelpEditor } from '../../components/SiteContentEditor.jsx'
import Toggle from '../../components/Toggle.jsx'
import useApi from '../../hooks/useApi.js'
import { formatAge } from '../../utils/format.js'
import { Badge, Head, Pager, Rows } from './ui.jsx'
import { send, useAction, useList } from './hooks.jsx'

const FILTERS = [['', 'All'], ['OPEN', 'Open'], ['DONE', 'Done']]

function Inbox({ kind, title, hint, empty }) {
  const list = useList()
  const [status, setStatus] = useState('OPEN')
  const { data, error, loading, reload } = useApi('/admin/feedback', { kind, status, page: list.page - 1 })
  const action = useAction(reload)
  return (
    <>
      <Head title={title} hint={hint}>
        <div className="flex gap-2" role="group" aria-label="Show">
          {FILTERS.map(([value, label]) => <button key={value} aria-pressed={status === value} className={`chip ${status === value ? 'chip-on' : ''}`} onClick={() => { setStatus(value); list.setPage(1) }}>{label}</button>)}
        </div>
      </Head>
      {action.view}
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data?.items.length === 0 && <EmptyState title={empty} />}
      {data?.items.length > 0 && (
        <Rows>
          {data.items.map((item) => (
            <div key={item.id} className="p-4">
              <div className="flex flex-wrap items-center gap-2 text-xs text-muted">
                <strong className="text-sm text-fg">{item.userName}</strong>
                <a href={`mailto:${item.userEmail}`} className="text-glow">{item.userEmail}</a>
                <span>· {formatAge(item.createdAt)}</span>
                <Badge tone={item.status === 'OPEN' ? 'warn' : 'good'}>{item.status === 'OPEN' ? 'Open' : 'Done'}</Badge>
              </div>
              <p className="mt-2 whitespace-pre-wrap text-sm wrap-anywhere">{item.message}</p>
              <div className="mt-3 flex gap-2">
                <button className="btn btn-ghost btn-sm" disabled={action.busy} onClick={() => action.run(send('put', `/admin/feedback/${item.id}/status`, { status: item.status === 'OPEN' ? 'DONE' : 'OPEN' }))}>
                  {item.status === 'OPEN' ? <><Check className="size-3.5" />Mark done</> : <><RotateCcw className="size-3.5" />Reopen</>}
                </button>
                <button className="btn btn-ghost btn-sm text-red-500!" disabled={action.busy} onClick={() => action.run(send('delete', `/admin/feedback/${item.id}`), 'Delete this message?')}><Trash2 className="size-3.5" />Delete</button>
              </div>
            </div>
          ))}
        </Rows>
      )}
      <Pager list={list} data={data} />
    </>
  )
}

export const Tickets = () => <Inbox kind="tickets" title="Support Tickets" hint="Contact Support and Report a Problem messages from users." empty="No tickets" />
export const Messages = () => <Inbox kind="messages" title="Contact Messages" hint="Feedback that people sent from the website." empty="No messages" />

export function Faq() {
  return (
    <>
      <Head title="FAQ Management" hint="The questions and the user guide of the Help page. Everyone sees a change when they open or come back to the page." />
      <HelpEditor />
    </>
  )
}

function AssistantForm({ start, reload }) {
  const [draft, setDraft] = useState({ enabled: start.enabled, instructions: start.instructions })
  const [state, setState] = useState({})
  const change = (patch) => { setDraft({ ...draft, ...patch }); setState({}) }

  async function save(event) {
    event.preventDefault()
    setState({ busy: true })
    try {
      await api.put('/admin/assistant', draft)
      setState({ done: 'Saved. The assistant uses it from the next question.' })
      reload()
    } catch (error) {
      setState({ error })
    }
  }

  return (
    <form onSubmit={save} className="flex flex-col gap-4">
      <section className="card p-4">
        <Toggle label="AI Assistant" hint="Off: the chat button stays, but the assistant says it is switched off." checked={draft.enabled} onChange={(enabled) => change({ enabled })} />
        <p className="mt-2 text-xs text-muted">
          {start.aiConnected ? 'An AI service is connected: it answers any question.' : 'No AI service is connected yet, so the assistant answers from its built-in help topics. Add the key to the .env file of the server to connect one.'}
        </p>
      </section>
      <section className="card p-4">
        <label className="field">
          Extra instructions
          <textarea className="input min-h-36" maxLength={3000} value={draft.instructions} onChange={(event) => change({ instructions: event.target.value })} placeholder="For example: Always answer in short sentences. Our support hours are 9 to 5." />
        </label>
        <p className="mt-1.5 text-xs text-muted">Added to the rules the assistant already follows. {draft.instructions.length}/3000</p>
      </section>
      <div className="flex flex-wrap items-center gap-3">
        <button className="btn btn-primary" disabled={state.busy}><Save className="size-4" />{state.busy ? 'Saving…' : 'Save changes'}</button>
        {state.done && <p role="status" className="text-sm font-semibold text-emerald-500">{state.done}</p>}
        {state.error && <ErrorMessage error={state.error} />}
      </div>
    </form>
  )
}

export function AssistantAdmin() {
  const { data, error, loading, reload } = useApi('/admin/assistant')
  return (
    <>
      <Head title="AI Assistant Management" hint="Switch the assistant on or off and tell it how to answer." />
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data && <AssistantForm start={data} reload={reload} />}
    </>
  )
}
