import type { Role } from '../api/types'

const STYLES: Record<Role, string> = {
  TEACHER: 'bg-violet-500/15 text-violet-200 ring-violet-400/30',
  STUDENT: 'bg-emerald-500/15 text-emerald-200 ring-emerald-400/30',
  DEVELOPER: 'bg-amber-500/15 text-amber-200 ring-amber-400/30',
}

export default function RoleBadge({ role, className = '' }: { role: Role; className?: string }) {
  return (
    <span
      className={`inline-flex items-center rounded-full px-2.5 py-1 text-[10px] font-semibold uppercase tracking-[0.14em] ring-1 ring-inset ${
        STYLES[role] ?? 'bg-slate-500/15 text-slate-300 ring-slate-500/30'
      } ${className}`}
    >
      {role}
    </span>
  )
}
