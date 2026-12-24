import { BadgeCheck } from 'lucide-react'

/** Shown next to the name of the platform's own (admin) accounts. */
export default function Verified({ show }) {
  if (!show) return null
  return <BadgeCheck className="verified inline size-3.5 shrink-0 fill-[#8b7cff] align-[-2px] text-bg light:fill-brand" aria-label="Verified" />
}
