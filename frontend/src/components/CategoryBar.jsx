import { ChevronDown, Grip } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import useClickOutside from '../hooks/useClickOutside.js'
import { MAIN_CATEGORIES, readCategory, useCategories } from '../utils/categories.js'

/** The category chips. Phones scroll through all of them; wider screens show a few and "More". */
export default function CategoryBar({ className = '' }) {
  const [params, setParams] = useSearchParams()
  const CATEGORIES = useCategories()
  const selected = readCategory(params)
  const [open, setOpen] = useState(false)
  const close = useCallback(() => setOpen(false), [])
  const ref = useClickOutside(open, close)
  const row = useRef(null)

  // on phones every category is in the row, so bring the chosen one into sight
  useEffect(() => {
    const chip = row.current.querySelector('[aria-pressed="true"]')
    if (!chip) return
    const box = row.current.getBoundingClientRect()
    const place = chip.getBoundingClientRect()
    if (place.right > box.right) row.current.scrollLeft += place.right - box.right
    else if (place.left < box.left) row.current.scrollLeft -= box.left - place.left
  }, [selected])

  const rest = CATEGORIES.slice(MAIN_CATEGORIES)
  const hidden = rest.find(([value]) => value === selected)

  function select(value) {
    const next = new URLSearchParams(params)
    next.delete('page')
    if (value) next.set('category', value)
    else next.delete('category')
    close()
    setParams(next, { replace: true }) // Back leaves the page instead of stepping through chips
  }

  return (
    <div role="group" aria-label="Categories" className={`category-bar glass-bar sticky top-16 z-20 -mx-3 flex gap-2 md:gap-2.5 px-3 py-2.5 sm:-mx-5 sm:px-5 md:top-18 ${className}`}>
      <div ref={row} className="flex min-w-0 gap-2 overflow-x-auto [scrollbar-width:none] md:gap-2.5">
        {[['', 'All', Grip], ...CATEGORIES].map(([value, label, Icon], index) => (
          // wider screens keep the later ones under "More"
          <button key={value} onClick={() => select(value)} aria-pressed={selected === value} className={`chip max-md:gap-2 ${selected === value ? 'chip-on' : ''} ${index > MAIN_CATEGORIES ? 'md:hidden' : ''}`}>
            {/* "All" has its picture on phones only */}
            <Icon className={`size-4.5 ${value ? '' : 'md:hidden'}`} />
            {/* the design uses the short name on phones */}
            {value === 'TECH' ? <><span className="md:hidden">Tech</span><span className="max-md:hidden">{label}</span></> : label}
          </button>
        ))}
      </div>
      <div ref={ref} className="relative shrink-0 max-md:hidden">
        <button onClick={() => setOpen(!open)} aria-expanded={open} className={`chip ${hidden ? 'chip-on' : ''}`}>
          {hidden ? hidden[1] : 'More'}<ChevronDown className="size-4" />
        </button>
        {open && (
          <div className="card glass-pop absolute right-0 top-12 z-30 max-h-[60dvh] w-56 overflow-y-auto p-2" data-no-pull>
            {rest.map(([value, label, Icon]) => (
              <button key={value} onClick={() => select(value)} aria-pressed={selected === value} className={`menu-item ${selected === value ? 'bg-surface2 font-semibold text-glow' : ''}`}>
                <Icon className="size-4" />{label}
              </button>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}
