import { useEffect, useRef } from 'react'

/** Closes a menu on a click elsewhere or the Escape key. */
export default function useClickOutside(open, close) {
  const ref = useRef(null)

  useEffect(() => {
    if (!open) return undefined
    const onPointer = (event) => !ref.current?.contains(event.target) && close()
    const onKey = (event) => event.key === 'Escape' && close()
    document.addEventListener('pointerdown', onPointer)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onPointer)
      document.removeEventListener('keydown', onKey)
    }
  }, [open, close])

  return ref
}
