/** An on/off switch with its name and explanation. */
export default function Toggle({ label, hint, checked, onChange, disabled }) {
  return (
    <button type="button" role="switch" aria-checked={checked} aria-label={label} onClick={() => onChange(!checked)} disabled={disabled} className="flex w-full items-center gap-4 py-2 text-left disabled:opacity-60">
      <span className="min-w-0 flex-1">
        <span className="block text-sm font-semibold">{label}</span>
        {hint && <span className="mt-0.5 block text-xs text-muted">{hint}</span>}
      </span>
      <span aria-hidden="true" className={`flex h-6.5 w-11.5 shrink-0 items-center rounded-full p-0.75 transition ${checked ? 'bg-accent' : 'bg-line'}`}>
        <span className={`size-5 rounded-full bg-white shadow transition ${checked ? 'translate-x-5' : ''}`} />
      </span>
    </button>
  )
}
