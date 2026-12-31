import { useSite } from '../site/useSite.js'

/** The site name with its first letter in red. */
export function Wordmark() {
  const { site } = useSite()
  const [first, ...rest] = Array.from(site.siteName)
  return <><span className="logo-word">{first}</span>{rest.join('')}</>
}

/** The mark and the name. large is the one of the sign-in pages: the mark floats above the name. */
export default function Logo({ className = '', large = false }) {
  if (large) {
    return (
      <span className={`flex flex-col items-center ${className}`}>
        <img src="/logo.png" alt="" width="128" height="128" className="logo-float size-28" />
        <span aria-hidden="true" className="logo-streak" />
        <span className="mt-2 text-2xl font-extrabold tracking-tight"><Wordmark /></span>
      </span>
    )
  }
  return (
    <span className={`flex items-center gap-2 text-[24px] font-extrabold tracking-tight ${className}`}>
      <img src="/logo.png" alt="" width="40" height="40" className="logo-mark size-10 shrink-0 md:size-12" />
      <span><Wordmark /></span>
    </span>
  )
}
