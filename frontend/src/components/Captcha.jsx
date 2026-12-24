import { RefreshCw } from 'lucide-react'
import { useEffect, useState } from 'react'
import api from '../api/client.js'
import { useRefresh } from '../refresh/useRefresh.js'

/** The picture code for register and login. Shows nothing when the server has it switched off. */
export default function Captcha({ version, onNew }) {
  const [captcha, setCaptcha] = useState({ key: null })
  const { version: pageVersion } = useRefresh()
  const key = `${version}-${pageVersion}`

  useEffect(() => {
    const controller = new AbortController()
    let url
    api.get('/auth/captcha', { responseType: 'blob', signal: controller.signal })
      .then((response) => {
        if (response.status === 204) return setCaptcha({ key, off: true })
        url = URL.createObjectURL(response.data)
        return setCaptcha({ key, url, id: response.headers['x-captcha-id'] })
      })
      .catch((error) => {
        if (controller.signal.aborted) return
        setCaptcha({ key, problem: error.response?.status === 429 ? 'Too many tries. Wait a minute.' : 'The code could not be loaded.' })
      })
    return () => {
      controller.abort()
      if (url) URL.revokeObjectURL(url)
    }
  }, [key])

  if (captcha.off) return null
  const ready = captcha.key === key && captcha.url

  return (
    <div className="field">
      <label htmlFor="captchaAnswer">Type the numbers in the picture</label>
      <div className="flex items-center gap-2">
        {ready
          ? <img src={captcha.url} alt="Verification code" width="180" height="60" className="rounded-xl border border-line" />
          : <div className={`h-15 w-45 rounded-xl ${captcha.problem ? 'grid place-items-center bg-surface2 px-2 text-center font-normal' : 'skeleton'}`}>{captcha.key === key && captcha.problem}</div>}
        <button type="button" className="icon-btn text-fg" onClick={onNew} aria-label="Show a new code"><RefreshCw className="size-4.5" /></button>
      </div>
      <input type="hidden" name="captchaId" value={captcha.id ?? ''} />
      <input key={key} id="captchaAnswer" className="input tracking-[0.3em]" name="captchaAnswer" inputMode="numeric" autoComplete="off" maxLength={5} required />
    </div>
  )
}
