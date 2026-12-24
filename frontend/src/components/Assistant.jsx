import { SendHorizontal, Sparkles, Trash2, X } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import api, { errorMessage } from '../api/client.js'
import useApi from '../hooks/useApi.js'
import { OPEN_ASSISTANT } from '../utils/assistant.js'

const SUGGESTIONS = [
  'How do I upload a video?',
  'How do I change my channel name?',
  'Where is my short video?',
  'Password kaise badlu?',
]

const iconButton = 'grid size-9 shrink-0 place-items-center rounded-full transition hover:bg-surface2'

function Bubble({ role, children }) {
  return (
    <p className={`max-w-[85%] whitespace-pre-wrap break-words rounded-2xl px-3.5 py-2.5 text-[13.5px] leading-relaxed ${role === 'USER' ? 'self-end rounded-br-md bg-accent text-white' : 'self-start rounded-bl-md bg-surface2'}`}>
      {children}
    </p>
  )
}

/** The open chat window. The messages live in the parent, so closing it keeps them. */
function Panel({ messages, setMessages, busy, setBusy, onClose }) {
  const [text, setText] = useState('')
  const [error, setError] = useState('')
  const { data: status } = useApi('/assistant')
  const list = useRef(null)

  useEffect(() => {
    list.current.scrollTop = list.current.scrollHeight
  }, [messages, busy, error])

  async function ask(question) {
    const asked = [...messages, { role: 'USER', text: question }]
    setMessages(asked)
    setText('')
    setError('')
    setBusy(true)
    // the server takes a short history, starting with a question
    const history = asked.slice(-9)
    while (history[0].role !== 'USER') history.shift()
    try {
      const { data } = await api.post('/assistant', {
        messages: history.map((message) => ({ role: message.role, text: message.text.slice(0, 2000) })),
      })
      setMessages([...asked, { role: 'ASSISTANT', text: data.reply, fallback: status?.ai && !data.ai }])
    } catch (failure) {
      // put the question back so it can be sent again
      setMessages(messages)
      setText(question)
      setError(errorMessage(failure))
    } finally {
      setBusy(false)
    }
  }

  function submit(event) {
    event.preventDefault()
    if (text.trim() && !busy) ask(text.trim())
  }

  return (
    <div role="dialog" aria-label="AI Assistant" data-no-pull onKeyDown={(event) => event.key === 'Escape' && onClose()}
      className="card glass-pop fixed inset-x-2 bottom-[calc(5.25rem+env(safe-area-inset-bottom))] z-40 flex h-[min(34rem,calc(100dvh-9.5rem))] flex-col overflow-hidden shadow-2xl md:left-auto md:right-5 md:w-96 lg:bottom-5">
      <div className="flex items-center gap-2.5 border-b border-line py-2.5 pl-3.5 pr-2">
        <span className="grid size-9 shrink-0 place-items-center rounded-full bg-linear-to-br from-accent to-accent2 text-white"><Sparkles className="size-4.5" /></span>
        <div className="min-w-0 flex-1">
          <h2 className="text-sm font-bold">AI Assistant</h2>
          <p className="text-[11.5px] text-muted">{status?.ai ? 'Answered by Claude AI' : 'Quick help with MiniTube'}</p>
        </div>
        {messages.length > 0 && (
          <button className={iconButton} onClick={() => setMessages([])} disabled={busy} aria-label="Clear chat" title="Clear chat"><Trash2 className="size-4" /></button>
        )}
        <button className={iconButton} onClick={onClose} aria-label="Close assistant"><X className="size-4.5" /></button>
      </div>

      <div ref={list} aria-live="polite" className="flex flex-1 flex-col gap-2.5 overflow-y-auto overscroll-contain p-3.5">
        <Bubble role="ASSISTANT">Salam! How can I help? Ask in English or Roman Urdu.</Bubble>
        {messages.map((message, index) => (
          <div key={index} className="contents">
            <Bubble role={message.role}>{message.text}</Bubble>
            {message.fallback && <span className="-mt-1.5 text-[11px] text-muted">The AI is not available right now, so this is a built-in answer.</span>}
          </div>
        ))}
        {busy && <Bubble role="ASSISTANT"><span className="animate-pulse text-muted">Writing…</span></Bubble>}
        {error && <p role="alert" className="text-xs font-semibold text-red-500">{error}</p>}
        {messages.length === 0 && (
          <div className="mt-auto flex flex-col items-start gap-2 pt-2">
            {SUGGESTIONS.map((suggestion) => (
              <button key={suggestion} className="rounded-full border border-line px-3.5 py-2 text-left text-[12.5px] font-medium transition hover:border-accent" onClick={() => ask(suggestion)}>{suggestion}</button>
            ))}
          </div>
        )}
      </div>

      <form onSubmit={submit} className="border-t border-line p-2.5">
        <div className="flex gap-2">
          <input autoFocus className="input rounded-full" value={text} onChange={(event) => setText(event.target.value)} maxLength={2000} placeholder="Type your question…" aria-label="Your question" />
          <button className="btn btn-primary size-10.5 shrink-0 rounded-full p-0" disabled={!text.trim() || busy} aria-label="Send"><SendHorizontal className="size-4.5" /></button>
        </div>
        <p className="mt-1.5 px-1 text-[10.5px] leading-snug text-muted">
          {status?.ai
            ? 'What you type is sent to Anthropic, so never type passwords. AI can make mistakes.'
            : 'Never type passwords here.'}
        </p>
      </form>
    </div>
  )
}

/** The round button in the corner of every page, and the chat it opens. hidden leaves out the button. */
export default function Assistant({ hidden = false }) {
  const [open, setOpen] = useState(false)
  const [messages, setMessages] = useState([])
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    const show = () => setOpen(true)
    window.addEventListener(OPEN_ASSISTANT, show)
    return () => window.removeEventListener(OPEN_ASSISTANT, show)
  }, [])

  if (open) {
    return <Panel messages={messages} setMessages={setMessages} busy={busy} setBusy={setBusy} onClose={() => setOpen(false)} />
  }
  if (hidden) return null
  return (
    <button onClick={() => setOpen(true)} aria-label="Open AI Assistant" title="AI Assistant"
      className="halo fixed bottom-[calc(5.5rem+env(safe-area-inset-bottom))] right-3 z-30 grid size-13 place-items-center rounded-full bg-linear-to-br from-accent to-accent2 text-white shadow-lg shadow-accent/40 transition hover:scale-105 lg:bottom-6 lg:right-6">
      <Sparkles className="size-6" />
    </button>
  )
}
