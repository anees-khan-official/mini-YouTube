import { CircleCheck, Download, Monitor, Share, Smartphone } from 'lucide-react'
import { install, useInstall } from '../utils/install.js'

const agent = navigator.userAgent
// iPads say they are Macs, but have a touch screen
const apple = /iPhone|iPad|iPod/.test(agent) || (/Macintosh/.test(agent) && navigator.maxTouchPoints > 1)
const android = /Android/.test(agent)

const WAYS = [
  { id: 'apple', icon: Share, title: 'iPhone or iPad (Safari)', steps: ['Press the Share button.', 'Choose "Add to Home Screen".', 'Press Add.'] },
  { id: 'android', icon: Smartphone, title: 'Android (Chrome)', steps: ['Open the browser menu (three dots).', 'Choose "Install app" or "Add to Home screen".', 'Press Install.'] },
  { id: 'computer', icon: Monitor, title: 'Computer (Chrome or Edge)', steps: ['Press the install button at the right end of the address bar.', 'Press Install.'] },
]
const mine = apple ? 'apple' : android ? 'android' : 'computer'

/** Puts MiniTube on the home screen, where it opens without the browser around it. */
export default function Install() {
  const state = useInstall()

  return (
    <div className="mx-auto max-w-160">
      <h1 className="mb-4 flex items-center gap-2.5"><Download className="size-6 text-glow" />Install app</h1>
      {state === 'installed' ? (
        <p role="status" className="card flex items-center gap-3 p-4 text-sm"><CircleCheck className="size-6 shrink-0 text-green-500" />MiniTube is installed on this device.</p>
      ) : (
        <>
          <div className="card flex flex-wrap items-center gap-4 p-4">
            <img src="/icons/icon-192.png" alt="" className="size-14 rounded-2xl" />
            <p className="min-w-0 flex-1 text-sm text-muted">Get an icon on your home screen and use MiniTube like an app, on the full screen.</p>
            {state === 'ready' && <button className="btn btn-primary" onClick={install}><Download className="size-4" />Install MiniTube</button>}
          </div>
          {!window.isSecureContext && (
            <p className="mt-3 rounded-xl border border-amber-500/30 bg-amber-500/10 px-4 py-3 text-sm">
              This page was opened over http. An iPhone can still add it to the Home Screen; other browsers need an https address to install it as an app.
            </p>
          )}
          <div className="mt-4 flex flex-col gap-3">
            {[...WAYS].sort((a, b) => (b.id === mine) - (a.id === mine)).map(({ id, icon: Icon, title, steps }) => (
              <section key={id} className={`card p-4 ${id === mine ? 'border-accent' : ''}`}>
                <h2 className="flex items-center gap-2.5 text-sm font-bold"><Icon className="size-4.5 text-glow" />{title}</h2>
                <ol className="mt-2 list-decimal pl-5 text-sm text-muted">
                  {steps.map((step) => <li key={step}>{step}</li>)}
                </ol>
              </section>
            ))}
          </div>
        </>
      )}
    </div>
  )
}
