import { useSyncExternalStore } from 'react'

/** Whether the screen matches the CSS media query, following changes such as turning the phone. */
export default function useMediaQuery(query) {
  return useSyncExternalStore(
    (changed) => {
      const list = window.matchMedia(query)
      list.addEventListener('change', changed)
      return () => list.removeEventListener('change', changed)
    },
    () => window.matchMedia(query).matches,
  )
}
