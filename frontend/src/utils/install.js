import { useSyncExternalStore } from 'react'

// Chrome and Edge offer the installation once, early; it is kept here until asked for
let offer = null
let done = false
const listeners = new Set()
const changed = () => listeners.forEach((listener) => listener())

window.addEventListener('beforeinstallprompt', (event) => {
  event.preventDefault()
  offer = event
  changed()
})
window.addEventListener('appinstalled', () => {
  offer = null
  done = true
  changed()
})

/** Opened from the home screen or as a desktop app. */
export const isInstalled = () => window.matchMedia('(display-mode: standalone)').matches || navigator.standalone === true

export async function install() {
  const event = offer
  if (!event) return
  offer = null // each offer can be used once
  changed()
  await event.prompt()
}

function subscribe(listener) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

/** 'installed', 'ready' (one button installs it) or 'manual' (the browser's menu does). */
export const useInstall = () => useSyncExternalStore(subscribe, () => (done || isInstalled() ? 'installed' : offer ? 'ready' : 'manual'))
