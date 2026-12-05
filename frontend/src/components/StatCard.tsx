import type { ReactNode } from 'react'

/** KPI tile. Values always come from real API responses, never hard-coded. */
export default function StatCard({
  label,
  value,
  hint,
  accent = 'cyan',
  loading = false,
}: {
  label: string
  value: ReactNode
  hint?: string
  accent?: 'cyan' | 'violet' | 'emerald' | 'amber' | 'rose'
  loading?: boolean
}) {
  const accents: Record<string, string> = {
    cyan: 'text-cyan-300 from-cyan-400/40',
    violet: 'text-violet-300 from-violet-400/40',
    emerald: 'text-emerald-300 from-emerald-400/40',
    amber: 'text-amber-300 from-amber-400/40',
    rose: 'text-rose-300 from-rose-400/40',
  }
  const chosen = accents[accent] ?? accents.cyan
  const textColor = chosen.split(' ')[0]

  return (
    <div className="group relative overflow-hidden rounded-2xl border border-slate-800/80 bg-slate-900/70 p-5 shadow-sm transition duration-200 hover:-translate-y-0.5 hover:border-slate-700 hover:shadow-lg hover:shadow-black/20">
      <div className={`pointer-events-none absolute inset-x-0 top-0 h-px bg-gradient-to-r to-transparent ${chosen}`} />
      <p className="text-[11px] font-medium uppercase tracking-[0.14em] text-slate-500">{label}</p>
      <p className={`mt-2 text-3xl font-semibold tabular-nums tracking-tight ${textColor}`}>
        {loading ? <span className="inline-block h-8 w-16 animate-pulse rounded bg-slate-800" /> : value}
      </p>
      {hint && !loading && <p className="mt-1.5 text-[11px] text-slate-500">{hint}</p>}
    </div>
  )
}
