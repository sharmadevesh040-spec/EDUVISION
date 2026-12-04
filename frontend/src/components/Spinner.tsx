export default function Spinner({ label = 'Loading...', className = '' }: { label?: string; className?: string }) {
  return (
    <div className={`flex items-center gap-3 text-sm text-slate-400 ${className}`} role="status" aria-live="polite">
      <span className="relative flex h-4 w-4">
        <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-cyan-400/30" />
        <span className="relative inline-flex h-4 w-4 animate-spin rounded-full border-2 border-slate-700 border-t-cyan-400" />
      </span>
      <span>{label}</span>
    </div>
  )
}
