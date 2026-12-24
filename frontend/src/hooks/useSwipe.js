import { useRef, useState } from 'react'

const START = 8 // movement that makes a press a drag
const ENOUGH = 40 // movement that changes the slide

/**
 * Sideways swiping with a finger or dragging with the mouse. onSwipe gets 1 for a move to the
 * left (next) and -1 for a move to the right (previous). offset is how far the drag has gone.
 */
export default function useSwipe(onSwipe, enabled = true) {
  const [offset, setOffset] = useState(0)
  const start = useRef(null)
  const moved = useRef(false)

  function release(event) {
    if (!start.current) return
    const dx = event.clientX - start.current.x
    start.current = null
    setOffset(0)
    if (moved.current && event.type === 'pointerup' && Math.abs(dx) >= ENOUGH) onSwipe(dx < 0 ? 1 : -1)
  }

  const handlers = {
    onPointerDown(event) {
      moved.current = false
      if (enabled && event.isPrimary && event.button === 0) start.current = { x: event.clientX, y: event.clientY }
    },
    onPointerMove(event) {
      if (!start.current) return
      const dx = event.clientX - start.current.x
      if (!moved.current) {
        if (Math.abs(dx) < START || Math.abs(dx) < Math.abs(event.clientY - start.current.y)) return
        moved.current = true
        // keeps the drag alive when the mouse leaves the element
        event.currentTarget.setPointerCapture(event.pointerId)
      }
      setOffset(dx)
    },
    onPointerUp: release,
    onPointerCancel: release,
    // a drag that began on a link or a button must not also press it
    onClickCapture(event) {
      if (!moved.current) return
      moved.current = false
      event.preventDefault()
      event.stopPropagation()
    },
    onDragStart: (event) => event.preventDefault(),
  }

  return { offset, handlers }
}
