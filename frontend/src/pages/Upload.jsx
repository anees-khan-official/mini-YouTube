import { CircleCheck, CloudUpload } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import EmptyState from '../components/EmptyState.jsx'
import { usePermissions } from '../permissions/usePermissions.js'
import { discardSession, uploadInChunks } from '../api/chunkedUpload.js'
import api, { errorMessage } from '../api/client.js'
import { uploadThumbnail } from '../api/thumbnail.js'
import CategorySelect from '../components/CategorySelect.jsx'
import ThumbnailField from '../components/ThumbnailField.jsx'
import { formatSize, statusLabels } from '../utils/format.js'

const VIDEO_FILE = /\.(mp4|m4v|mov|3gp|3g2|webm|mkv|avi|wmv|flv|mpg|mpeg|ts|mts|m2ts|ogv)$/i
const MAX_SIZE = 2 * 1024 ** 3 // the server enforces its own limit too

function checkFile(file) {
  if (!VIDEO_FILE.test(file.name)) return 'Only video files are allowed.'
  if (file.size === 0) return 'The file is empty.'
  if (file.size > MAX_SIZE) return 'The file is larger than 2 GB.'
  return ''
}

export default function Upload() {
  const { gate } = usePermissions()
  const [file, setFile] = useState(null)
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [category, setCategory] = useState('OTHER')
  const [phase, setPhase] = useState('idle') // idle | uploading | finishing | failed | done
  const [sent, setSent] = useState(0)
  const [message, setMessage] = useState('')
  const [resumable, setResumable] = useState(false)
  const [video, setVideo] = useState(null)
  const [status, setStatus] = useState(null)
  const [dragging, setDragging] = useState(false)
  const [picture, setPicture] = useState(null)
  const [pictureProblem, setPictureProblem] = useState('')
  const session = useRef(null)
  const controller = useRef(null)

  const busy = phase === 'uploading' || phase === 'finishing'
  const locked = busy || resumable
  const percent = file?.size ? Math.min(Math.round((sent / file.size) * 100), 100) : 0

  function abandon() {
    controller.current?.abort()
    if (session.current) discardSession(session.current)
    session.current = null
  }

  // Leaving the page cancels an unfinished upload
  useEffect(() => () => abandon(), [])

  // Warn before the tab is closed during an upload
  useEffect(() => {
    if (!busy) return undefined
    const warn = (event) => event.preventDefault()
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [busy])

  useEffect(() => {
    if (!video || status === 'READY' || status === 'FAILED') return undefined
    const timer = setInterval(() => {
      api.get(`/videos/upload/${video.id}/status`)
        .then((response) => setStatus(response.data.processingStatus))
        .catch(() => {})
    }, 5000)
    return () => clearInterval(timer)
  }, [video, status])

  // A file dropped next to the box must not make the browser open it and leave the page
  useEffect(() => {
    const block = (event) => event.preventDefault()
    window.addEventListener('dragover', block)
    window.addEventListener('drop', block)
    return () => {
      window.removeEventListener('dragover', block)
      window.removeEventListener('drop', block)
    }
  }, [])

  function chooseFile(chosen) {
    const problem = chosen ? checkFile(chosen) : ''
    setFile(problem ? null : chosen)
    setMessage(problem)
    setSent(0)
    if (chosen && !problem && !title) setTitle(chosen.name.replace(/\.[^.]+$/, '').slice(0, 255))
  }

  function drop(event) {
    event.preventDefault()
    setDragging(false)
    if (!locked && event.dataTransfer.files[0]) chooseFile(event.dataTransfer.files[0])
  }

  async function upload(event) {
    event?.preventDefault()
    if (!title.trim()) {
      setMessage('Please enter a title.')
      return
    }
    const current = new AbortController()
    controller.current = current
    setPhase('uploading')
    setMessage('')
    try {
      const saved = await uploadInChunks({
        file,
        title,
        description,
        category,
        session,
        signal: current.signal,
        onProgress: setSent,
        onFinishing: () => setPhase('finishing'),
      })
      if (picture) {
        // the video is already saved, so a problem here is only mentioned
        await uploadThumbnail(saved.id, picture)
          .catch((error) => setPictureProblem(`The thumbnail was not saved: ${errorMessage(error)}`))
      }
      setVideo(saved)
      setStatus(saved.processingStatus)
      setResumable(false)
      setPhase('done')
    } catch (error) {
      if (current.signal.aborted) return
      setMessage(errorMessage(error))
      setResumable(Boolean(session.current))
      setPhase('failed')
    }
  }

  function cancel() {
    abandon()
    setResumable(false)
    setSent(0)
    setPhase('idle')
    setMessage('Upload cancelled.')
  }

  function reset() {
    setFile(null)
    setPicture(null)
    setPictureProblem('')
    setTitle('')
    setDescription('')
    setCategory('OTHER')
    setSent(0)
    setVideo(null)
    setStatus(null)
    setPhase('idle')
  }

  // the server decides who may upload; a finished upload keeps its page even if it was switched off meanwhile
  if (phase !== 'done' && gate('UPLOAD') === 'hide') {
    return <EmptyState title="Uploads are switched off">New videos cannot be uploaded right now. Please come back later.</EmptyState>
  }
  if (phase !== 'done' && gate('UPLOAD') === 'login') {
    return <EmptyState title="Sign in to upload"><Link to="/login" state={{ from: '/upload' }} className="text-glow">Login</Link> or <Link to="/register" className="text-glow">create an account</Link> to upload a video.</EmptyState>
  }
  if (phase === 'done') {
    return (
      <div className="card mx-auto max-w-140 p-8 text-center">
        <CircleCheck className="mx-auto mb-4 size-14 text-green-500" />
        <h1>Upload complete</h1>
        <p role="status" className="mt-2 text-sm text-muted wrap-anywhere">
          "{video.title}" was uploaded. Status: <strong className="text-fg">{statusLabels[status]}</strong>
        </p>
        {pictureProblem && <p role="alert" className="mt-2 text-sm text-red-500">{pictureProblem}</p>}
        <div className="mt-6 flex flex-wrap justify-center gap-3">
          <Link to={`/watch/${video.id}`} className="btn btn-primary">View video</Link>
          <Link to="/my-videos" className="btn btn-ghost">My Videos</Link>
          <button className="btn btn-ghost" onClick={reset}>Upload another</button>
        </div>
      </div>
    )
  }

  return (
    <div className="mx-auto max-w-140">
      <h1 className="mb-5">Upload video</h1>
      <form className="card flex flex-col gap-4 p-6" onSubmit={upload}>
        <label
          onDragOver={(e) => { e.preventDefault(); setDragging(true) }}
          onDragLeave={() => setDragging(false)}
          onDrop={drop}
          className={`flex cursor-pointer flex-col items-center gap-2 rounded-2xl border-2 border-dashed p-7 text-center transition focus-within:border-accent ${dragging ? 'border-accent bg-accent/15' : 'border-accent/50 bg-accent/5'} ${locked ? 'pointer-events-none opacity-60' : ''}`}
        >
          <span className="grid size-12 place-items-center rounded-2xl bg-linear-to-br from-accent to-accent2 text-white"><CloudUpload className="size-6" /></span>
          <strong className="text-sm wrap-anywhere">{file ? file.name : 'Drop a video here'}</strong>
          <span className="text-xs text-muted">{file ? `${formatSize(file.size)} · click to change` : 'or click to choose · up to 2 GB · under 1 minute goes to Shorts'}</span>
          <input
            type="file" className="sr-only" aria-label="Video file" disabled={locked}
            accept="video/*,.mkv,.avi,.wmv,.flv,.ts,.mts,.m2ts"
            onChange={(e) => { chooseFile(e.target.files[0] ?? null); e.target.value = '' }}
          />
        </label>
        <label className="field">
          Title
          <input className="input" value={title} onChange={(e) => setTitle(e.target.value)} maxLength={255} disabled={locked} required />
        </label>
        <CategorySelect value={category} onChange={(e) => setCategory(e.target.value)} disabled={locked} />
        <label className="field">
          Description
          <textarea className="input" value={description} onChange={(e) => setDescription(e.target.value)} maxLength={5000} rows={4} disabled={locked} placeholder="Tell people about this video" />
        </label>

        <ThumbnailField file={picture} onChange={setPicture} disabled={locked} />

        {(busy || resumable) && (
          <div>
            <div className="mb-1.5 flex justify-between text-xs">
              <span>{phase === 'finishing' ? 'Checking the file…' : `${formatSize(sent)} of ${formatSize(file.size)}`}</span>
              <strong>{percent}%</strong>
            </div>
            <div role="progressbar" aria-valuenow={percent} aria-valuemin={0} aria-valuemax={100} className="h-2 overflow-hidden rounded-full bg-surface2">
              <div className="h-full bg-linear-to-r from-accent to-accent2 transition-[width]" style={{ width: `${percent}%` }} />
            </div>
          </div>
        )}
        {message && <p className="text-sm text-red-500" role="alert">{message}</p>}

        <div className="flex gap-3">
          {!locked && <button className="btn btn-primary h-11 flex-1" disabled={!file}>Upload</button>}
          {phase === 'failed' && resumable && <button type="button" className="btn btn-primary flex-1" onClick={upload}>Retry</button>}
          {(phase === 'uploading' || resumable) && phase !== 'finishing' && (
            <button type="button" className="btn btn-ghost flex-1" onClick={cancel}>Cancel upload</button>
          )}
        </div>
      </form>
    </div>
  )
}
