import type { ReactNode } from 'react'
import type { ClassLeaderboard } from '../api/types'
import { useApi } from '../api/useApi'
import EmptyState from './EmptyState'
import ErrorBanner from './ErrorBanner'
import Spinner from './Spinner'

const MEDALS = ['🥇', '🥈', '🥉']

function rankBadge(rank: number) {
  const medal = MEDALS[rank - 1]
  if (medal) return <span aria-hidden>{medal}</span>
  return <span className="tabular-nums text-xs text-slate-500">#{rank}</span>
}

/**
 * Ranked best quiz score per enrolled student for one class.
 * Uses the same server-side Leaderboard endpoint as the JSON API, so a student
 * only ever sees a class they are enrolled in.
 */
export default function ClassLeaderboardCard({
  classId,
  className,
  action,
}: {
  classId: number | null
  className?: string
  action?: ReactNode
}) {
  const board = useApi<ClassLeaderboard>(classId === null ? null : `/api/quiz/leaderboard/class/${classId}`)
  const rows = board.data?.rows ?? []

  return (
    <section className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
      <div className="mb-4 flex items-start justify-between gap-3">
        <div>
          <h2 className="text-sm font-semibold text-slate-200">Class leaderboard</h2>
          <p className="text-xs text-slate-500">
            {className ?? board.data?.className ?? 'Best quiz score per student'}
          </p>
        </div>
        {action ?? (
          <span className="rounded-full border border-slate-700 px-2.5 py-1 text-[10px] font-semibold uppercase tracking-wide text-slate-400">
            Quiz
          </span>
        )}
      </div>

      {classId === null && (
        <EmptyState icon="🏆" title="No class selected" hint="Pick a class to see its leaderboard." />
      )}
      {classId !== null && board.loading && <Spinner label="Loading leaderboard…" />}
      {classId !== null && !board.loading && board.error && (
        <ErrorBanner error={board.error} title="Leaderboard unavailable" />
      )}
      {classId !== null && !board.loading && !board.error && rows.length === 0 && (
        <EmptyState
          icon="🏆"
          title="No quiz attempts yet"
          hint="Rankings appear after students submit a quiz."
        />
      )}
      {classId !== null && !board.loading && !board.error && rows.length > 0 && (
        <ol className="divide-y divide-slate-800/70">
          {rows.map((row) => (
            <li key={row.studentId} className="flex items-center gap-3 py-2.5 text-sm">
              <span className="flex h-7 w-8 items-center justify-center">{rankBadge(row.rank)}</span>
              <span className="min-w-0 flex-1 truncate font-medium text-slate-200">{row.name}</span>
              <span className="text-xs text-slate-500">
                {row.attempts} {row.attempts === 1 ? 'attempt' : 'attempts'}
              </span>
              <span className="w-12 text-right tabular-nums font-semibold text-cyan-300">
                {row.bestPercentage}%
              </span>
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
