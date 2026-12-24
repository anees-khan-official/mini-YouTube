const word = <>Mini<span className="logo-word">Tube</span></>

/** The mark and the name. large is the one of the sign-in pages: the mark floats above the name. */
export default function Logo({ className = '', large = false }) {
  if (large) {
    return (
      <span className={`flex flex-col items-center ${className}`}>
        <img src="/logo.png" alt="" width="128" height="128" className="logo-float size-28" />
        <span aria-hidden="true" className="logo-streak" />
        <span className="mt-2 text-2xl font-extrabold tracking-tight">{word}</span>
      </span>
    )
  }
  return (
    <span className={`flex items-center gap-2 text-[21px] font-extrabold tracking-tight ${className}`}>
      <img src="/logo.png" alt="" width="40" height="40" className="logo-mark size-9 shrink-0 md:size-10.5" />
      <span>{word}</span>
    </span>
  )
}
