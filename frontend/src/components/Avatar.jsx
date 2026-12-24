import { useState } from 'react'

const sizes = { xs: 'size-6 text-[10px]', sm: 'size-9 text-xs', md: 'size-12 text-sm', lg: 'size-20 text-2xl' }
const colors = [
  'from-violet-600 to-fuchsia-600',
  'from-blue-600 to-indigo-700',
  'from-sky-500 to-blue-700',
  'from-emerald-500 to-teal-700',
  'from-amber-500 to-pink-600',
  'from-rose-500 to-purple-700',
]

/** The profile photo, or the initials when there is none. */
export default function Avatar({ name, src, size = 'sm' }) {
  const [failed, setFailed] = useState(null) // the photo that could not be loaded
  if (src && failed !== src) {
    return <img src={src} alt="" onError={() => setFailed(src)} className={`max-w-none shrink-0 rounded-full object-cover ${sizes[size]}`} />
  }
  const initials = name.trim().split(/\s+/).slice(0, 2).map((word) => Array.from(word)[0]).join('').toUpperCase()
  // the same name always gets the same color
  const hash = Array.from(name).reduce((sum, letter) => sum + letter.codePointAt(0), 0)
  return (
    <span aria-hidden="true" className={`grid shrink-0 place-items-center rounded-full bg-linear-to-br font-bold text-white ${colors[hash % colors.length]} ${sizes[size]}`}>
      {initials}
    </span>
  )
}
