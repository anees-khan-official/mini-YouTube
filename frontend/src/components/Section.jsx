import { ArrowRight } from 'lucide-react'
import { Link } from 'react-router-dom'

/** A heading with its icon and an optional "See All" link, followed by the content. */
export default function Section({ title, icon: Icon, iconClass = '', after, to, className = '', children }) {
  return (
    <section className={`mb-8 ${className}`}>
      <div className="mb-3 flex items-center justify-between gap-3">
        <h2 className="flex min-w-0 items-center gap-2.5 text-[17px] font-bold">
          {Icon && <Icon className={`size-5.5 shrink-0 ${iconClass}`} />}
          <span className="truncate">{title}</span>
          {after}
        </h2>
        {to && (
          <Link to={to} className="flex shrink-0 items-center gap-1.5 text-[13px] font-semibold text-glow hover:underline" aria-label={`See all ${title}`}>
            <span>See All</span><ArrowRight className="size-4" />
          </Link>
        )}
      </div>
      {children}
    </section>
  )
}
