import { Camera, LoaderCircle } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import api from '../../api/client.js'
import { useAuth } from '../../auth/useAuth.js'
import Avatar from '../../components/Avatar.jsx'
import ErrorMessage from '../../components/ErrorMessage.jsx'
import { squarePhoto } from '../../utils/photo.js'
import { Card, FormCard } from './Panel.jsx'

function Photo() {
  const { user, updateUser } = useAuth()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  async function change(send) {
    setBusy(true)
    setError(null)
    try {
      updateUser((await send()).data)
    } catch (failure) {
      setError(failure)
    } finally {
      setBusy(false)
    }
  }

  function upload(event) {
    const file = event.target.files[0]
    event.target.value = '' // so the same file can be chosen again
    if (!file) return
    change(async () => {
      const body = new FormData()
      const picture = await squarePhoto(file).catch(() => {
        throw Object.assign(new Error(), { response: { status: 415, data: { detail: 'Choose a picture file' } } })
      })
      body.set('file', picture, 'photo.jpg')
      return api.put('/me/avatar', body)
    })
  }

  return (
    <Card title="Profile photo" hint="Shown next to your videos.">
      <div className="flex flex-wrap items-center gap-4">
        <Avatar name={user.name} src={user.avatarUrl} size="lg" />
        <label className={`btn btn-primary cursor-pointer ${busy ? 'pointer-events-none opacity-60' : ''}`}>
          {busy ? <LoaderCircle className="size-4 animate-spin" /> : <Camera className="size-4" />}
          {user.avatarUrl ? 'Change photo' : 'Add photo'}
          <input type="file" accept="image/*" onChange={upload} className="sr-only" aria-label="Profile photo file" />
        </label>
        {user.avatarUrl && (
          <button className="btn btn-ghost" disabled={busy} onClick={() => change(() => api.delete('/me/avatar'))}>Remove</button>
        )}
      </div>
      {error && <div className="mt-3"><ErrorMessage error={error} /></div>}
    </Card>
  )
}

/** The name, description and photo of your channel. */
export default function Profile() {
  const { user, updateUser } = useAuth()
  const save = async (values) => updateUser((await api.put('/me/profile', values)).data)

  return (
    <>
      <Photo />
      <FormCard title="Channel details" hint="Everyone can see these." button="Save" done="Your channel was updated." onSave={save}>
        <label className="field">Channel name<input className="input" name="name" defaultValue={user.name} required maxLength={150} /></label>
        <label className="field">Description<textarea className="input min-h-28" name="about" defaultValue={user.about ?? ''} maxLength={1000} placeholder="What is your channel about?" /></label>
      </FormCard>
      <Link to={`/channel/${user.id}`} className="text-sm font-semibold text-glow">View your channel</Link>
    </>
  )
}
