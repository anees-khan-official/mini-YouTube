import { ArrowRight, ChevronRight } from 'lucide-react'
import { Link } from 'react-router-dom'

/**
 * A heading with its icon and an optional "See All" link, followed by the content.
 * phoneTo is a "See All" that phones show even when there is nothing to list yet.
 */
export default function Section({ title, icon: Icon, iconClass = '', to, phoneTo, className = '', children }) {
  const target = to ?? phoneTo
  return (
    <section className={`mb-8 ${className}`}>
      <div className="mb-3 flex items-center justify-between gap-3">
        <h2 className="flex min-w-0 items-center gap-2.5 text-[17px] font-bold max-md:gap-3.5 max-md:text-lg">
          {Icon && <Icon className={`size-5.5 shrink-0 max-md:size-6.5 ${iconClass}`} />}
          <span className="truncate">{title}</span>
        </h2>
        {target && (
          <Link to={target} className={`flex shrink-0 items-center gap-1.5 text-[13px] font-semibold text-glow hover:underline ${to ? '' : 'md:hidden'}`} aria-label={`See all ${title}`}>
            <span>See All</span><ArrowRight className="size-4 max-md:hidden" /><ChevronRight className="size-4 md:hidden" />
          </Link>
        )}
      </div>
      {children}
    </section>
  )
}
