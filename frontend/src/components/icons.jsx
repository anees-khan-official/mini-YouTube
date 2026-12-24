/** Icons drawn to match the design where the icon set has nothing close. */

function Icon({ children, ...props }) {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" {...props}>
      {children}
    </svg>
  )
}

export function CreateIcon(props) {
  return (
    <Icon {...props}>
      <rect x="2" y="5" width="15" height="14" rx="3" />
      <path d="m17 10.5 5-3v9l-5-3" />
      <path d="M9.5 9v6M6.5 12h6" />
    </Icon>
  )
}

/** A two-colour flame for "Trending" on phones. */
export function FireIcon(props) {
  return (
    <svg viewBox="0 0 24 24" aria-hidden="true" {...props}>
      <path fill="#ff5a36" className="light:fill-accent" d="M12 1.5c.7 3.3 2.400 5 4.200 6.800 1.900 1.900 3.600 3.800 3.600 7A7.800 7.800 0 0 1 12 23a7.800 7.800 0 0 1-7.800-7.700c0-2.700 1.200-4.500 2.700-6 .3 1.500 1 2.400 2.100 2.900C8.700 8.300 9.800 4.500 12 1.500Z" />
      <path fill="#ffc23c" className="light:fill-[#8a8a8a]" d="M12.3 12c2.1 2.100 3.700 3.700 3.700 6.200a4 4 0 0 1-8 0c0-1.600.8-2.700 1.700-3.600.2.800.6 1.400 1.300 1.700 0-1.700.4-3 1.300-4.300Z" />
    </svg>
  )
}

/** Rising bars with an arrow: the picture of the empty "Trending" card. */
export function RisingIcon(props) {
  return (
    <Icon {...props}>
      <path d="M5 21v-4M11 21v-7M17 21V11" strokeWidth="3.4" strokeLinecap="butt" />
      <path d="m3 13 6-6 4 3 7-7M14.500 3H20v5.500" strokeWidth="2.2" />
    </Icon>
  )
}

/** The bottom bar's "Subscriptions": a screen with a play sign and two little aerials. */
export function TvIcon(props) {
  return (
    <Icon {...props}>
      <rect x="3" y="7" width="18" height="14" rx="3.5" />
      <path d="m8.500 2.500 3.500 4 3.500-4" />
      <path d="M10 11v6l5-3Z" fill="currentColor" />
    </Icon>
  )
}

export function SubscriptionsIcon(props) {
  return (
    <Icon {...props}>
      <rect x="3" y="7.5" width="18" height="13.5" rx="3" />
      <path d="M7 3.8h10" />
      <path d="M12 11.3v6M9 14.3h6" />
    </Icon>
  )
}
