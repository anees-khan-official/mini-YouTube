import { Check, Plus, RotateCcw, Save, Trash2 } from 'lucide-react'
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

const MAX_ANSWERS = 200

function AssistantForm({ start, reload }) {
  const [draft, setDraft] = useState({ enabled: start.enabled, instructions: start.instructions, answers: start.answers ?? [] })
  const [state, setState] = useState({})
  const change = (patch) => { setDraft({ ...draft, ...patch }); setState({}) }
  const edit = (index, patch) => change({ answers: draft.answers.map((item, i) => (i === index ? { ...item, ...patch } : item)) })
  const remove = (index) => change({ answers: draft.answers.filter((_, i) => i !== index) })
  const add = () => change({ answers: [...draft.answers, { question: '', answer: '' }] })

  async function save(event) {
    event.preventDefault()
    // a half written row would be refused by the server: leave out the empty ones
    const answers = draft.answers.filter((item) => item.question.trim() || item.answer.trim())
    if (answers.some((item) => !item.question.trim() || !item.answer.trim())) {
      setState({ error: new Error('Every question needs an answer, and every answer a question.') })
      return
    }
    setState({ busy: true })
    try {
      await api.put('/admin/assistant', { ...draft, answers })
      setState({ done: 'Saved. The assistant uses it from the next question.' })
      setDraft({ ...draft, answers })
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
          {start.aiConnected ? 'An AI service is connected: it answers any question that is not in your list below.' : 'No AI service is used: the assistant answers the questions you write below, and then the built-in help topics.'}
        </p>
      </section>

      <section className="card p-4">
        <h2 className="text-sm font-semibold">Questions and answers <span className="font-normal text-muted">· {draft.answers.length}/{MAX_ANSWERS}</span></h2>
        <p className="mt-1 text-xs text-muted">
          When someone asks this question the assistant gives this answer. Different words, Roman Urdu and small spelling mistakes are understood, so write each question once, plainly.
        </p>
        {draft.answers.length === 0 && <p className="mt-3 text-sm text-muted">No questions yet. Press Add question.</p>}
        <ul className="mt-3 flex flex-col gap-3">
          {draft.answers.map((item, index) => (
            <li key={index} className="rounded-xl border border-line p-3">
              <div className="flex items-start gap-2">
                <label className="field min-w-0 flex-1">
                  Question
                  <input className="input" maxLength={200} value={item.question} onChange={(event) => edit(index, { question: event.target.value })} placeholder="For example: What is Java?" />
                </label>
                <button type="button" onClick={() => remove(index)} aria-label={`Remove question ${index + 1}`} title="Remove" className="mt-6 grid size-9 shrink-0 place-items-center rounded-lg text-muted hover:bg-surface2 hover:text-red-500"><Trash2 className="size-4" /></button>
              </div>
              <label className="field mt-2">
                Answer
                <textarea className="input min-h-20" maxLength={2000} value={item.answer} onChange={(event) => edit(index, { answer: event.target.value })} placeholder="What the assistant says" />
              </label>
            </li>
          ))}
        </ul>
        <button type="button" className="btn btn-ghost mt-3" disabled={draft.answers.length >= MAX_ANSWERS} onClick={add}><Plus className="size-4" />Add question</button>
      </section>

      {start.aiConnected && (
        <section className="card p-4">
          <label className="field">
            Extra instructions
            <textarea className="input min-h-36" maxLength={3000} value={draft.instructions} onChange={(event) => change({ instructions: event.target.value })} placeholder="For example: Always answer in short sentences. Our support hours are 9 to 5." />
          </label>
          <p className="mt-1.5 text-xs text-muted">Only used by the AI service. {draft.instructions.length}/3000</p>
        </section>
      )}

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
      <Head title="AI Assistant Management" hint="Switch the assistant on or off and write the questions it answers." />
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={reload} />}
      {data && <AssistantForm start={data} reload={reload} />}
    </>
  )
}
