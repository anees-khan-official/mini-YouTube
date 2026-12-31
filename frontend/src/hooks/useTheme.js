import { useSyncExternalStore } from 'react'

const listeners = new Set()
const device = window.matchMedia('(prefers-color-scheme: light)')
// a new name since the black and white design: a choice saved for the old look does not hide it
// (index.html reads the same name)
const KEY = 'look'

/** 'dark', 'light' or 'system' (follow the device). */
function readChoice() {
  try {
    return localStorage.getItem(KEY) || 'dark'
  } catch {
    return 'dark'
  }
}

let choice = readChoice()

const resolve = () => (choice === 'system' ? (device.matches ? 'light' : 'dark') : choice)

function apply() {
  document.documentElement.dataset.theme = resolve()
  // the colour of the phone's status bar and the installed app's title bar
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', resolve() === 'light' ? '#ffffff' : '#050505')
  listeners.forEach((listener) => listener())
}

device.addEventListener('change', apply)

function setTheme(next) {
  choice = next
  try {
    localStorage.setItem(KEY, next)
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
