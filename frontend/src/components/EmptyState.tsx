import type { ReactNode } from 'react'

/** Friendly zero-data state so an empty API response still looks intentional. */
export default function EmptyState({
  icon = '\u2728',
  title,
  hint,
  action,
}: {
  icon?: string
  title: string
  hint?: string
  action?: ReactNode
}) {
  return (
    <div className="rounded-2xl border border-dashed border-slate-700/80 bg-slate-950/40 px-6 py-10 text-center">
      <div className="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-2xl bg-slate-800/80 text-xl shadow-inner shadow-black/20">
        <span aria-hidden>{icon}</span>
      </div>
      <p className="text-sm font-medium text-slate-200">{title}</p>
      {hint && <p className="mx-auto mt-1.5 max-w-md text-xs leading-relaxed text-slate-500">{hint}</p>}
      {action && <div className="mt-4 flex justify-center">{action}</div>}
    </div>
  )
}
