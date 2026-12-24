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

export function SubscriptionsIcon(props) {
  return (
    <Icon {...props}>
      <rect x="3" y="7.5" width="18" height="13.5" rx="3" />
      <path d="M7 3.8h10" />
      <path d="M12 11.3v6M9 14.3h6" />
    </Icon>
  )
}
