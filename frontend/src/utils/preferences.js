import { useSyncExternalStore } from 'react'

// Choices that belong to this browser and not to the account
const KEY = 'preferences'
const DEFAULTS = { autoplay: false, autoplayNext: true, speed: 1, dataSaver: false, badge: true, volume: 1, shortsVolume: 1, muted: false }

const listeners = new Set()

function load() {
  try {
    return { ...DEFAULTS, ...JSON.parse(localStorage.getItem(KEY)) }
  } catch {
    return DEFAULTS
  }
}

let current = load()

export const getPreferences = () => current

export function setPreference(name, value) {
  current = { ...current, [name]: value }
  try {
    localStorage.setItem(KEY, JSON.stringify(current))
  } catch {
    // private browsing: the choice just is not remembered
  }
  listeners.forEach((listener) => listener())
}

function subscribe(listener) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export const usePreferences = () => useSyncExternalStore(subscribe, getPreferences)
