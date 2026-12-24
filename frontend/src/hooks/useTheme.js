import { useSyncExternalStore } from 'react'

const listeners = new Set()
const device = window.matchMedia('(prefers-color-scheme: light)')

/** 'dark', 'light' or 'system' (follow the device). */
function readChoice() {
  try {
    return localStorage.getItem('theme') || 'dark'
  } catch {
    return 'dark'
  }
}

let choice = readChoice()

const resolve = () => (choice === 'system' ? (device.matches ? 'light' : 'dark') : choice)

function apply() {
  document.documentElement.dataset.theme = resolve()
  listeners.forEach((listener) => listener())
}

device.addEventListener('change', apply)

function setTheme(next) {
  choice = next
  try {
    localStorage.setItem('theme', next)
  } catch {
    // private browsing: the choice just is not remembered
  }
  apply()
}

function subscribe(listener) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

/** Every switch on screen shows the same theme: [shown, setTheme, choice]. */
export default function useTheme() {
  const shown = useSyncExternalStore(subscribe, () => document.documentElement.dataset.theme || 'dark')
  const chosen = useSyncExternalStore(subscribe, () => choice)
  return [shown, setTheme, chosen]
}
