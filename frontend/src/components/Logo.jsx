export default function Logo({ className = '' }) {
  return (
    <span className={`flex items-center gap-2.5 text-[21px] font-extrabold tracking-tight ${className}`}>
      <svg viewBox="0 0 32 32" className="size-8.5 shrink-0" aria-hidden="true">
        <defs>
          <linearGradient id="logo-fill" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stopColor="#a43bff" />
            <stop offset="1" stopColor="#4a14f0" />
          </linearGradient>
        </defs>
        <path d="M3 6.2C3 3 6.4 1.1 9.1 2.7l18.3 10.4c2.8 1.6 2.8 4.2 0 5.8L9.1 29.3C6.400 30.900 3 29 3 25.800Z" fill="url(#logo-fill)" />
        <path d="M11 10.5v11l9.5-5.500Z" fill="#fff" />
      </svg>
      <span>Mini<span className="text-glow">Tube</span></span>
    </span>
  )
}
