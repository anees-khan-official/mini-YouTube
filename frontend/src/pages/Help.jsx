import { BookOpen, Bug, ChevronDown, CircleQuestionMark, Headset, MessageCircle, Search, SearchX } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { usePermissions } from '../permissions/usePermissions.js'
import { useSite } from '../site/useSite.js'
import { openAssistant } from '../utils/assistant.js'

const tile = 'card flex flex-col items-start gap-1 px-5 py-4 text-left transition hover:border-glow/60'

function Tile({ icon: Icon, title, hint, active = false, ...props }) {
  const body = (
    <>
      <Icon className="mb-2 size-6" aria-hidden="true" />
      <span className="text-[17px] font-bold">{title}</span>
      <span className="text-sm text-muted">{hint}</span>
    </>
  )
  const className = `${tile} ${active ? 'border-glow/70' : ''}`
  return props.to
    ? <Link className={className} {...props}>{body}</Link>
    : <button className={className} aria-pressed={props.pressed} {...props}>{body}</button>
}

function Faqs({ list }) {
  return (
    <div className="flex flex-col gap-2.5">
      {list.map(({ question, answer }) => (
        <details key={question} className="card group px-4 py-3.5">
          <summary className="flex cursor-pointer list-none items-center justify-between gap-3 text-sm font-semibold">
            {question}<ChevronDown className="size-4 shrink-0 transition group-open:rotate-180" />
          </summary>
          <p className="mt-2 text-sm text-muted">{answer}</p>
        </details>
      ))}
    </div>
  )
}

function Guide({ guide }) {
  return (
    <div className="flex flex-col gap-3">
      {guide.map(({ title, steps }) => (
        <section key={title} className="card px-5 py-4">
          <h2 className="text-[15px] font-bold">{title}</h2>
          <ol className="mt-2 list-decimal space-y-1.5 pl-5 text-sm text-muted">
            {steps.map((step) => <li key={step}>{step}</li>)}
          </ol>
        </section>
      ))}
    </div>
  )
}

export default function Help() {
  const { site } = useSite()
  const { gate } = usePermissions()
  const { faqs: questions, guide } = site
  const [view, setView] = useState(null) // nothing under the tiles until one is chosen or something is searched
  const [search, setSearch] = useState('')
  const words = search.toLowerCase().split(/\s+/).filter(Boolean)
  const found = questions.filter(({ question, answer }) => words.every((word) => `${question} ${answer}`.toLowerCase().includes(word)))

  return (
    <div className="mx-auto max-w-200">
      <h1 className="text-center text-3xl font-bold">How can we help you?</h1>
      <p className="mt-1.5 text-center text-sm text-muted">Find answers and get support for {site.siteName}.</p>

      <label className="mt-5 flex h-13 items-center gap-3 rounded-2xl border border-(--glass-line) bg-surface/60 px-4 focus-within:border-accent">
        <Search className="size-5 shrink-0" aria-hidden="true" />
        <input type="search" value={search} onChange={(event) => { setSearch(event.target.value); setView(event.target.value.trim() ? 'faqs' : null) }} placeholder="Search for help…" aria-label="Search for help" className="w-full bg-transparent text-[15px] outline-none placeholder:text-muted" />
      </label>

      <div className="mt-4 grid gap-3 sm:grid-cols-2">
        <Tile icon={MessageCircle} title="AI Assistant" hint="Ask anything" onClick={openAssistant} />
        <Tile icon={CircleQuestionMark} title="FAQs" hint="Common questions" active={view === 'faqs' && !search} pressed={view === 'faqs' && !search} onClick={() => { setView(view === 'faqs' ? null : 'faqs'); setSearch('') }} />
        <Tile icon={BookOpen} title="User Guide" hint="Learn how to use" active={view === 'guide'} pressed={view === 'guide'} onClick={() => setView(view === 'guide' ? null : 'guide')} />
        {gate('REPORT') !== 'hide' && <Tile icon={Headset} title="Contact Support" hint="Get assistance" to="/feedback?kind=support" />}
        {gate('REPORT') !== 'hide' && <Tile icon={Bug} title="Report a Problem" hint="Submit an issue" to="/feedback?kind=problem" />}
      </div>

      <div className="mt-6">
        {view === 'guide' ? <Guide guide={guide} /> : !view ? null : found.length > 0 ? <Faqs list={found} /> : (
          <div className="card flex flex-col items-center gap-3 px-4 py-8 text-center">
            <SearchX className="size-7 text-muted" />
            <p className="text-sm text-muted">Nothing matches "{search}".</p>
            <button className="btn btn-primary btn-sm" onClick={openAssistant}>Ask the AI Assistant</button>
          </div>
        )}
      </div>
    </div>
  )
}
