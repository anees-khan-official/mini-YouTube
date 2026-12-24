import { Film } from 'lucide-react'

export default function EmptyState({ title, icon: Icon = Film, children }) {
  return (
    <div className="flex flex-col items-center gap-3 py-16 text-center">
      <span className="grid size-16 place-items-center rounded-2xl bg-surface2 text-muted"><Icon className="size-7" /></span>
      <p className="font-semibold">{title}</p>
      {children && <div className="text-sm text-muted">{children}</div>}
    </div>
  )
}
