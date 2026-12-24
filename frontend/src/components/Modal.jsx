import { X } from 'lucide-react'
import { useEffect, useRef } from 'react'
import { createPortal } from 'react-dom'

/**
 * A box above the page, from the bottom on phones. Escape, the X and a click outside close it.
 * side: a tall panel on the right of wide screens, used for the comments of a short.
 */
export default function Modal({ title, onClose, side = false, children }) {
  const box = useRef(null)

  // on the window, because a button that becomes disabled drops the focus out of the box
  useEffect(() => {
    const onKey = (event) => event.key === 'Escape' && onClose()
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])

  // keys then go to the box, and afterwards back to the button that opened it
  useEffect(() => {
    const opener = document.activeElement
    box.current.focus({ preventScroll: true })
    return () => opener?.focus?.({ preventScroll: true })
  }, [])

  return createPortal(
    <div
      data-no-pull
      onClick={(event) => event.target === event.currentTarget && onClose()}
      className={`fixed inset-0 z-50 flex items-end justify-center ${side ? 'bg-black/30 md:items-stretch md:justify-end md:bg-transparent md:p-3' : 'bg-black/55 backdrop-blur-sm sm:items-center sm:p-4'}`}
    >
      <div
        ref={box}
        role="dialog"
        aria-modal="true"
        aria-label={title}
        tabIndex={-1}
        className={`card glass-pop flex w-full flex-col overflow-hidden rounded-b-none outline-none ${side ? 'h-[70dvh] md:h-auto md:w-96 md:rounded-2xl' : 'max-h-[85dvh] sm:max-w-100 sm:rounded-2xl'}`}
      >
        <div className="flex items-center justify-between gap-3 border-b border-line py-2 pl-4 pr-2">
          <h2 className="truncate font-bold">{title}</h2>
          <button onClick={onClose} aria-label="Close" className="icon-btn shrink-0"><X className="size-4.5" /></button>
        </div>
        <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain p-4">{children}</div>
      </div>
    </div>,
    document.body,
  )
}
