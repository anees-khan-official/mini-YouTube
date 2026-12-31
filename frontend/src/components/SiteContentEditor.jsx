import { Plus, RotateCcw, Save, Trash2 } from 'lucide-react'
import { useState } from 'react'
import api from '../api/client.js'
import { useSite } from '../site/useSite.js'
import ErrorMessage from './ErrorMessage.jsx'
import Loading from './Loading.jsx'

const FIELD_LIMITS = { siteName: 30, title1: 40, title2: 40, tagline: 80, buttonText: 30 }

function Group({ title, hint, children }) {
  return (
    <section className="card p-4 sm:p-5">
      <h2 className="text-[15px] font-bold">{title}</h2>
      {hint && <p className="mt-0.5 text-xs text-muted">{hint}</p>}
      <div className="mt-3.5 flex flex-col gap-3.5">{children}</div>
    </section>
  )
}

function Text({ label, value, onChange, max }) {
  return (
    <label className="field">
      {label}
      <input className="input" value={value} maxLength={max} onChange={(event) => onChange(event.target.value)} />
    </label>
  )
}

/** The form itself; it starts from what the website shows now. */
function Form({ part, start, notice, onReset }) {
  const { saved, setSaved } = useSite()
  const [draft, setDraft] = useState(() => structuredClone({
    siteName: start.siteName, hero: start.hero, faqs: start.faqs,
    guide: start.guide.map((section) => ({ title: section.title, steps: section.steps.join('\n') })),
  }))
  const [state, setState] = useState({ done: notice })

  const change = (patch) => { setDraft({ ...draft, ...patch }); setState({}) }
  const changeHero = (patch) => change({ hero: { ...draft.hero, ...patch } })
  const edit = (key, index, patch) => change({ [key]: draft[key].map((item, i) => (i === index ? { ...item, ...patch } : item)) })
  const remove = (key, index) => change({ [key]: draft[key].filter((_, i) => i !== index) })

  async function save(event) {
    event.preventDefault()
    setState({ busy: true })
    try {
      const { data } = await api.put('/admin/site-content', {
        ...saved, // the switches and categories are kept
        siteName: draft.siteName,
        hero: draft.hero,
        // a row left empty is dropped
        faqs: draft.faqs.filter((faq) => faq.question.trim() || faq.answer.trim()),
        guide: draft.guide.filter((section) => section.title.trim()).map((section) => ({
          title: section.title,
          steps: section.steps.split('\n').map((step) => step.trim()).filter(Boolean),
        })),
      })
      setSaved(data)
      setState({ done: 'Saved. Everyone sees it when they open or come back to the page.' })
    } catch (error) {
      setState({ error })
    }
  }

  // only the texts of this tab go back to the built-in ones
  async function reset() {
    const what = part === 'help' ? 'the FAQs and the user guide' : 'the name and the home banner'
    if (!window.confirm(`Go back to the built-in texts for ${what}? What you edited there is removed.`)) return
    setState({ busy: true })
    try {
      const rest = part === 'help' ? { faqs: null, guide: null } : { siteName: null, hero: null }
      const { data } = await api.put('/admin/site-content', { ...saved, ...rest })
      setSaved(data)
      onReset() // builds the form again from the built-in texts
    } catch (error) {
      setState({ error })
    }
  }

  return (
    <form onSubmit={save} className="flex flex-col gap-4 pb-24">
      {part === 'general' && <>
      <Group title="Website name" hint="Shown in the top bar, the sign-in pages and the browser tab. The first letter is red.">
        <Text label="Name" value={draft.siteName} max={FIELD_LIMITS.siteName} onChange={(siteName) => change({ siteName })} />
      </Group>

      <Group title="Home banner" hint="The big banner at the top of the home page.">
        <div className="grid gap-3.5 sm:grid-cols-2">
          <Text label="First line" value={draft.hero.title1} max={FIELD_LIMITS.title1} onChange={(title1) => changeHero({ title1 })} />
          <Text label="Second line (in red)" value={draft.hero.title2} max={FIELD_LIMITS.title2} onChange={(title2) => changeHero({ title2 })} />
          <Text label="Small line under it" value={draft.hero.tagline} max={FIELD_LIMITS.tagline} onChange={(tagline) => changeHero({ tagline })} />
          <Text label="Button" value={draft.hero.buttonText} max={FIELD_LIMITS.buttonText} onChange={(buttonText) => changeHero({ buttonText })} />
        </div>
      </Group>
      </>}

      {part === 'help' && <>
      <Group title="Help: FAQs" hint="The questions and answers of the Help page.">
        {draft.faqs.map((faq, index) => (
          <div key={index} className="flex flex-col gap-2 rounded-xl border border-(--glass-line) p-3">
            <Text label={`Question ${index + 1}`} value={faq.question} max={200} onChange={(question) => edit('faqs', index, { question })} />
            <label className="field">
              Answer
              <textarea className="input min-h-20" value={faq.answer} maxLength={2000} onChange={(event) => edit('faqs', index, { answer: event.target.value })} />
            </label>
            <button type="button" className="btn btn-ghost btn-sm self-start text-red-500!" onClick={() => remove('faqs', index)}><Trash2 className="size-3.5" />Remove</button>
          </div>
        ))}
        <button type="button" className="btn btn-ghost btn-sm self-start" onClick={() => change({ faqs: [...draft.faqs, { question: '', answer: '' }] })}><Plus className="size-3.5" />Add a question</button>
      </Group>

      <Group title="Help: User guide" hint="Sections with steps. Write one step on each line.">
        {draft.guide.map((section, index) => (
          <div key={index} className="flex flex-col gap-2 rounded-xl border border-(--glass-line) p-3">
            <Text label={`Section ${index + 1}`} value={section.title} max={100} onChange={(title) => edit('guide', index, { title })} />
            <label className="field">
              Steps
              <textarea className="input min-h-24" value={section.steps} onChange={(event) => edit('guide', index, { steps: event.target.value })} />
            </label>
            <button type="button" className="btn btn-ghost btn-sm self-start text-red-500!" onClick={() => remove('guide', index)}><Trash2 className="size-3.5" />Remove</button>
          </div>
        ))}
        <button type="button" className="btn btn-ghost btn-sm self-start" onClick={() => change({ guide: [...draft.guide, { title: '', steps: '' }] })}><Plus className="size-3.5" />Add a section</button>
      </Group>
      </>}

      <div className="glass-pop fixed inset-x-0 bottom-[var(--bottom-bar)] z-20 border-t border-(--glass-line) px-4 py-3 lg:left-64">
        <div className="mx-auto flex max-w-220 flex-wrap items-center gap-3">
          <button className="btn btn-primary" disabled={state.busy}><Save className="size-4" />{state.busy ? 'Saving…' : 'Save changes'}</button>
          <button type="button" className="btn btn-ghost" onClick={reset} disabled={state.busy}><RotateCcw className="size-4" />Reset to built-in</button>
          {state.done && <p role="status" className="text-sm font-semibold text-emerald-500">{state.done}</p>}
          {state.error && <div className="w-full"><ErrorMessage error={state.error} /></div>}
        </div>
      </div>
    </form>
  )
}

/** part 'general': the name and the home banner. part 'help': the FAQs and the user guide of the Help page. */
function Editor({ part }) {
  const { site, ready } = useSite()
  const [round, setRound] = useState(0)
  if (!ready) return <Loading />
  return <Form key={round} part={part} start={site} notice={round > 0 ? 'Back to the built-in texts.' : undefined} onReset={() => setRound(round + 1)} />
}

export const GeneralEditor = () => <Editor part="general" />
export const HelpEditor = () => <Editor part="help" />
