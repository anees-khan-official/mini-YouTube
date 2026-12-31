import { ChevronDown, ChevronUp, Smile, Trash2 } from 'lucide-react'
import { useCallback, useEffect, useLayoutEffect, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import api from '../api/client.js'
import { useAuth } from '../auth/useAuth.js'
import { usePermissions } from '../permissions/usePermissions.js'
import { useRefresh } from '../refresh/useRefresh.js'
import { stickerCode, stickerOf } from '../utils/emoji.js'
import { formatAge, formatCount } from '../utils/format.js'
import Avatar from './Avatar.jsx'
import EmojiPanel from './EmojiPanel.jsx'
import ErrorMessage from './ErrorMessage.jsx'
import Loading from './Loading.jsx'
import Verified from './Verified.jsx'

const LIMIT = 1000 // as the server allows

/** Comments or replies, one page more at a time. */
function usePages(url) {
  const [state, setState] = useState({ items: [], next: 0, pages: 0, total: null })
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(true)
  const { version, track } = useRefresh()

  const load = useCallback((page) => api.get(url, { params: { page } })
    .then(({ data }) => {
      setError(null)
      setState((previous) => {
        const kept = page === 0 ? [] : previous.items
        const known = new Set(kept.map((item) => item.id))
        return {
          items: [...kept, ...data.items.filter((item) => !known.has(item.id))],
          next: page + 1,
          pages: data.totalPages,
          total: data.totalComments,
        }
      })
    })
    .catch(setError)
    .finally(() => setLoading(false)), [url])

  // the first page, again after a pull to refresh
  useEffect(() => {
    track(load(0))
  }, [load, version, track])

  function loadMore() {
    setLoading(true)
    setError(null)
    load(state.next)
  }

  return { ...state, setState, error, loading, more: state.next < state.pages, loadMore }
}

/** The box to write a comment or a reply in. */
function Composer({ label, onSend, onCancel }) {
  const { user } = useAuth()
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [picking, setPicking] = useState(false) // the emoji and stickers
  const field = useRef(null)
  const caret = useRef(null) // where the cursor goes after an emoji

  useLayoutEffect(() => {
    if (caret.current === null) return
    field.current.setSelectionRange(caret.current, caret.current)
    caret.current = null
  }, [text])

  function addEmoji(emoji) {
    const { selectionStart: start, selectionEnd: end } = field.current
    const next = text.slice(0, start) + emoji + text.slice(end)
    if (next.length > LIMIT) return
    caret.current = start + emoji.length
    setText(next)
  }

  /** Whether it was sent. */
  async function post(content) {
    setBusy(true)
    setError(null)
    try {
      await onSend(content)
      return true
    } catch (failure) {
      setError(failure)
      return false
    } finally {
      setBusy(false)
    }
  }

  async function submit(event) {
    event.preventDefault()
    if (!text.trim() || !(await post(text))) return
    setText('')
    setPicking(false)
  }

  // the written text stays for later
  async function sendSticker(id) {
    if (await post(stickerCode(id))) setPicking(false)
  }

  function closeOnEscape(event) {
    if (event.key !== 'Escape' || !picking) return
    event.stopPropagation() // the box around the comments of a short stays open
    setPicking(false)
    field.current.focus()
  }

  return (
    <form className="flex gap-3" onSubmit={submit} onKeyDown={closeOnEscape}>
      <Avatar name={user.name} src={user.avatarUrl} size={onCancel ? 'xs' : 'sm'} />
      <div className="min-w-0 flex-1">
        <div className="relative">
          <textarea
            ref={field}
            className="input block resize-none field-sizing-content max-h-40 pr-11!"
            aria-label={label}
            placeholder={label}
            value={text}
            onChange={(event) => setText(event.target.value)}
            maxLength={LIMIT}
            rows={1}
            autoFocus={Boolean(onCancel)}
          />
          <button type="button" onClick={() => setPicking(!picking)} aria-expanded={picking} aria-label="Emoji and stickers" className={`absolute bottom-1 right-1 grid size-8.5 place-items-center rounded-full transition hover:bg-surface2 ${picking ? 'text-glow' : 'text-muted'}`}>
            <Smile className="size-5" />
          </button>
        </div>
        {picking && <EmojiPanel onEmoji={addEmoji} onSticker={sendSticker} busy={busy} />}
        {error && <div className="mt-2"><ErrorMessage error={error} /></div>}
        {(text || onCancel || picking) && (
          <div className="mt-2 flex justify-end gap-2">
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => { setText(''); setPicking(false); onCancel?.() }}>Cancel</button>
            <button className="btn btn-primary btn-sm" disabled={busy || !text.trim()}>{onCancel ? 'Reply' : 'Comment'}</button>
          </div>
        )}
      </div>
    </form>
  )
}

function Comment({ comment, small, onReply, onDelete }) {
  const sticker = stickerOf(comment.text)

  return (
    <div className="flex gap-3">
      <Link to={`/channel/${comment.authorId}`} tabIndex={-1} aria-hidden="true" className="self-start">
        <Avatar name={comment.authorName} src={comment.authorAvatarUrl} size={small ? 'xs' : 'sm'} />
      </Link>
      <div className="min-w-0 flex-1">
        <p className="flex flex-wrap items-center gap-x-1.5 text-xs text-muted">
          <Link to={`/channel/${comment.authorId}`} className={`rounded-md font-semibold text-fg wrap-anywhere ${comment.creator ? 'bg-surface2 px-1.5 py-0.5' : ''}`}>{comment.authorName}</Link>
          <Verified show={comment.authorVerified} />
          <span>{formatAge(comment.createdAt)}</span>
        </p>
        {sticker
          ? <img src={`/stickers/${sticker.id}.svg`} alt={`${sticker.name} sticker`} className={`mt-1 ${small ? 'size-20' : 'size-24'}`} />
          : <p className="mt-1 whitespace-pre-wrap text-sm wrap-anywhere">{comment.text}</p>}
        <div className="mt-0.5 flex gap-1 text-xs font-semibold text-muted">
          {onReply && <button onClick={onReply} className="-ml-2 rounded-full px-2 py-1 hover:bg-surface2">Reply</button>}
          {comment.canDelete && (
            <button onClick={onDelete} aria-label={`Delete comment by ${comment.authorName}`} className={`flex items-center gap-1 rounded-full px-2 py-1 hover:bg-surface2 ${onReply ? '' : '-ml-2'}`}>
              <Trash2 className="size-3.5" />Delete
            </button>
          )}
        </div>
      </div>
    </div>
  )
}

function Replies({ commentId, mine, removed, onDelete }) {
  const { items, error, loading, more, loadMore } = usePages(`/comments/${commentId}/replies`)
  const shown = [...items, ...mine.filter((reply) => !items.some((item) => item.id === reply.id))]
    .filter((reply) => !removed.has(reply.id))

  return (
    <>
      {shown.map((reply) => <Comment key={reply.id} comment={reply} small onDelete={() => onDelete(reply)} />)}
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={loadMore} />}
      {!loading && more && <button onClick={loadMore} className="btn btn-ghost btn-sm self-start">More replies</button>}
    </>
  )
}

/** One comment with its replies. */
function Thread({ comment, onSend, onDelete, onCounted }) {
  const { user } = useAuth()
  const { gate } = usePermissions()
  const writing = user ? gate('COMMENT') : 'login' // allow, login (sign in first) or hide (switched off)
  const location = useLocation()
  const [open, setOpen] = useState(false)
  const [replying, setReplying] = useState(false)
  const [mine, setMine] = useState([]) // replies written just now
  const [removed, setRemoved] = useState(() => new Set())
  const [count, setCount] = useState(comment.replies)

  async function reply(text) {
    const created = await onSend(text, comment.id)
    setMine((list) => [...list, created])
    setCount((value) => value + 1)
    setOpen(true)
    setReplying(false)
  }

  async function remove(target) {
    if (!(await onDelete(target))) return
    setRemoved((set) => new Set(set).add(target.id))
    setMine((list) => list.filter((item) => item.id !== target.id))
    setCount((value) => value - 1)
    onCounted(-1)
  }

  async function removeAll() {
    if (await onDelete(comment)) onCounted(-1 - count, comment.id)
  }

  return (
    <div>
      <Comment comment={comment} onReply={writing === 'allow' ? () => setReplying(true) : undefined} onDelete={removeAll} />
      <div className="ml-12 flex flex-col gap-3">
        {writing === 'login' && <Link to="/login" state={{ from: location.pathname }} className="text-xs font-semibold text-muted">Login to reply</Link>}
        {replying && <Composer label={`Reply to ${comment.authorName}`} onSend={reply} onCancel={() => setReplying(false)} />}
        {count > 0 && (
          <button onClick={() => setOpen(!open)} aria-expanded={open} className="flex items-center gap-1.5 self-start rounded-full py-1 text-xs font-bold text-glow">
            {open ? <ChevronUp className="size-4" /> : <ChevronDown className="size-4" />}
            {formatCount(count, 'reply').replace('replys', 'replies')}
          </button>
        )}
        {open && count > 0 && <Replies commentId={comment.id} mine={mine} removed={removed} onDelete={remove} />}
      </div>
    </div>
  )
}

/** The comments of a video. onCount is told how many there are, replies included. */
export default function Comments({ videoId, onCount, heading = true }) {
  const { user } = useAuth()
  const { gate } = usePermissions()
  const writing = user ? gate('COMMENT') : 'login' // allow, login (sign in first) or hide (switched off)
  const location = useLocation()
  const { items, total, setState, error, loading, more, loadMore } = usePages(`/videos/${videoId}/comments`)
  const [problem, setProblem] = useState(null)

  useEffect(() => {
    if (total != null) onCount?.(total)
  }, [total, onCount])

  const count = useCallback((change, removedId) => setState((previous) => ({
    ...previous,
    total: previous.total + change,
    items: removedId ? previous.items.filter((item) => item.id !== removedId) : previous.items,
  })), [setState])

  async function send(text, parentId) {
    const { data } = await api.post(`/videos/${videoId}/comments`, { text, parentId })
    setState((previous) => ({ ...previous, total: previous.total + 1, items: parentId ? previous.items : [data, ...previous.items] }))
    return data
  }

  /** Asks first; answers whether the comment is gone. */
  async function remove(comment) {
    if (!window.confirm('Delete this comment?')) return false
    setProblem(null)
    try {
      await api.delete(`/comments/${comment.id}`)
      return true
    } catch (failure) {
      setProblem(failure)
      return false
    }
  }

  return (
    <section aria-label="Comments" className="flex flex-col gap-4">
      {heading && <h2 className="font-bold">{total == null ? 'Comments' : formatCount(total, 'Comment')}</h2>}
      {writing === 'allow' && <Composer label="Add a comment" onSend={(text) => send(text)} />}
      {writing === 'login' && <p className="text-sm text-muted"><Link to="/login" state={{ from: location.pathname }} className="font-semibold text-glow">Login</Link> to write a comment.</p>}
      {writing === 'hide' && <p className="text-sm text-muted">Writing comments is switched off right now.</p>}
      {problem && <ErrorMessage error={problem} />}
      {items.map((comment) => <Thread key={comment.id} comment={comment} onSend={send} onDelete={remove} onCounted={count} />)}
      {loading && <Loading />}
      {error && <ErrorMessage error={error} onRetry={loadMore} />}
      {!loading && !error && items.length === 0 && <p className="text-sm text-muted">{writing === 'hide' ? 'No comments yet.' : 'No comments yet. Write the first one.'}</p>}
      {!loading && more && <button onClick={loadMore} className="btn btn-ghost btn-sm self-center">Show more comments</button>}
    </section>
  )
}
