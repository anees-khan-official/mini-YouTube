import { Search } from 'lucide-react'
import Pagination from '../../components/Pagination.jsx'

/** A heading with a short line under it, and optional buttons on the right. */
export function Head({ title, hint, children }) {
  return (
    <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:flex-wrap sm:items-end">
      <div className="min-w-0 sm:flex-1">
        <h1 className="text-xl">{title}</h1>
        {hint && <p className="mt-0.5 text-sm text-muted">{hint}</p>}
      </div>
      {children && <div className="flex flex-wrap items-center gap-2 sm:justify-end">{children}</div>}
    </div>
  )
}

export function Stat({ label, value, hint }) {
  return (
    <div className="card p-4">
      <p className="text-xs font-semibold text-muted">{label}</p>
      <p className="mt-1 text-2xl font-bold">{value ?? '–'}</p>
      {hint && <p className="mt-0.5 text-xs text-muted">{hint}</p>}
    </div>
  )
}

export function SearchBox({ list, placeholder = 'Search' }) {
  function submit(event) {
    event.preventDefault()
    list.setQuery(new FormData(event.target).get('q').trim())
  }
  return (
    <form onSubmit={submit} role="search" className="flex h-10 w-full overflow-hidden sm:w-72 rounded-full border border-line bg-surface/60 focus-within:border-accent">
      <input key={list.query} name="q" type="search" defaultValue={list.query} placeholder={placeholder} aria-label={placeholder} className="min-w-0 flex-1 bg-transparent px-4 text-sm outline-none placeholder:text-muted" />
      <button aria-label="Search" className="grid w-11 place-items-center border-l border-line bg-surface2/60"><Search className="size-4" /></button>
    </form>
  )
}

export function Pager({ list, data }) {
  return data ? <Pagination page={list.page} totalPages={data.totalPages} onChange={list.setPage} /> : null
}

export function Badge({ children, tone = 'plain' }) {
  const look = { plain: 'bg-surface2 text-muted', good: 'bg-emerald-500/15 text-emerald-500', bad: 'bg-red-500/15 text-red-500', warn: 'bg-amber-500/15 text-amber-500', brand: 'bg-accent/15 text-glow' }
  return <span className={`inline-block rounded-full px-2.5 py-0.5 text-[11px] font-bold ${look[tone]}`}>{children}</span>
}

/** Vertical bars, one for each day. */
export function Bars({ items, label }) {
  const top = Math.max(1, ...items.map((item) => item.count))
  return (
    <div role="img" aria-label={label}>
      <div className="flex h-36 items-end gap-0.5 sm:gap-1">
        {items.map((item) => (
          <div key={item.day} title={`${item.day}: ${item.count}`} className="min-w-0 flex-1 rounded-t bg-linear-to-t from-accent2 to-accent" style={{ height: `${Math.max((item.count / top) * 100, item.count ? 4 : 1)}%`, opacity: item.count ? 1 : 0.25 }} />
        ))}
      </div>
      <div className="mt-1.5 flex justify-between text-[11px] text-muted"><span>{items[0]?.day}</span><span>{items.at(-1)?.day}</span></div>
    </div>
  )
}

/** The list of rows of a page: a card with a line between the rows. */
export function Rows({ children }) {
  return <div className="card divide-y divide-line overflow-hidden">{children}</div>
}
