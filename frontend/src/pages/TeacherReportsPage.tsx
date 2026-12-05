import { useCallback, useEffect, useState } from 'react'
import { apiFetch, downloadFile } from '../api/client'
import { useApi } from '../api/useApi'
import type { ClassDto } from '../api/types'
import DataTable, { type Column } from '../components/DataTable'
import EmptyState from '../components/EmptyState'
import ErrorBanner from '../components/ErrorBanner'
import { SkeletonTable } from '../components/Skeleton'
import { useToast } from '../components/Toast'

interface ReportRow {
  [key: string]: unknown
}

interface ReportJob {
  jobId: string
  classId: number
  status: 'PENDING' | 'RUNNING' | 'DONE' | 'FAILED' | string
  createdAt: string
  finishedAt: string | null
  rows: ReportRow[]
  rowCount: number
  error: string | null
}

const statusStyles: Record<string, string> = {
  PENDING: 'bg-slate-500/15 text-slate-300 ring-slate-500/30',
  RUNNING: 'bg-cyan-500/15 text-cyan-300 ring-cyan-500/30',
  DONE: 'bg-emerald-500/15 text-emerald-300 ring-emerald-500/30',
  FAILED: 'bg-rose-500/15 text-rose-300 ring-rose-500/30',
}

/**
 * Teacher report jobs: queue an asynchronous server-side report, then watch the job
 * move PENDING -> RUNNING -> DONE while polling the job list. The CSV endpoint streams
 * the same data as a download.
 */
export default function TeacherReportsPage() {
  const toast = useToast()
  const classes = useApi<ClassDto[]>('/api/classes')
  const [classId, setClassId] = useState<number | null>(null)
  const [jobs, setJobs] = useState<ReportJob[]>([])
  const [loading, setLoading] = useState(true)
  const [err, setErr] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [selectedJob, setSelectedJob] = useState<string | null>(null)
  const [downloading, setDownloading] = useState(false)

  useEffect(() => {
    if (classId === null && classes.data && classes.data.length > 0) {
      setClassId(classes.data[0].id)
    }
  }, [classes.data, classId])

  const load = useCallback(async () => {
    try {
      const list = await apiFetch<ReportJob[]>('/api/analytics/report-jobs')
      setJobs(list)
      setErr(null)
    } catch (e) {
      setErr(e instanceof Error ? e.message : String(e))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    void load()
    const timer = window.setInterval(() => {
      void load()
    }, 3000)
    return () => window.clearInterval(timer)
  }, [load])

  async function createJob() {
    if (classId === null || submitting) return
    setSubmitting(true)
    try {
      const created = await apiFetch<{ jobId: string }>(`/api/analytics/class/${classId}/report-jobs`, {
        method: 'POST',
      })
      setSelectedJob(created.jobId)
      await load()
      toast.success('Report queued. It will appear below as it runs.')
    } catch (e) {
      toast.error(e instanceof Error ? e.message : String(e))
    } finally {
      setSubmitting(false)
    }
  }

  async function exportCsv() {
    if (classId === null || downloading) return
    setDownloading(true)
    try {
      const cls = (classes.data ?? []).find((c) => c.id === classId)
      const safe = (cls?.name ?? `class-${classId}`).replace(/[^a-zA-Z0-9._-]+/g, '-')
      await downloadFile(`/api/analytics/class/${classId}/export.csv`, `${safe}-analytics.csv`)
      toast.success('CSV downloaded.')
    } catch (e) {
      toast.error(e instanceof Error ? e.message : String(e))
    } finally {
      setDownloading(false)
    }
  }

  const active = jobs.find((j) => j.jobId === selectedJob) ?? jobs.find((j) => j.status === 'DONE') ?? jobs[0] ?? null

  const jobColumns: Column<ReportJob>[] = [
    {
      key: 'status',
      header: 'Status',
      render: (j) => (
        <span className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ring-1 ring-inset ${statusStyles[j.status] ?? statusStyles.PENDING}`}>
          {j.status}
        </span>
      ),
    },
    { key: 'class', header: 'Class', render: (j) => `#${j.classId}` },
    { key: 'rows', header: 'Rows', align: 'right', render: (j) => j.rowCount },
    {
      key: 'created',
      header: 'Created',
      render: (j) => (j.createdAt ? new Date(j.createdAt).toLocaleTimeString() : '-'),
    },
    {
      key: 'view',
      header: '',
      align: 'right',
      render: (j) => (
        <button
          type="button"
          onClick={() => setSelectedJob(j.jobId)}
          aria-label={`View report job ${j.jobId}`}
          className="rounded-lg border border-slate-700 px-2.5 py-1 text-[11px] text-slate-300 transition hover:border-cyan-500/40 hover:text-cyan-300"
        >
          View
        </button>
      ),
    },
  ]

  const rowColumns: Column<ReportRow>[] = [
    { key: 'name', header: 'Student', render: (r) => <span className="font-medium text-slate-200">{String(r.name ?? '')}</span> },
    { key: 'email', header: 'Email', render: (r) => String(r.email ?? '') },
    { key: 'done', header: 'Completed', align: 'right', render: (r) => `${String(r.assignmentsCompleted ?? 0)}/${String(r.assignmentsTotal ?? 0)}` },
    { key: 'completion', header: 'Completion', align: 'right', render: (r) => `${String(r.avgCompletionPercent ?? 0)}%` },
    { key: 'quiz', header: 'Avg quiz', align: 'right', render: (r) => `${String(r.avgQuizScore ?? 0)}%` },
    { key: 'time', header: 'Time (min)', align: 'right', render: (r) => Math.round(Number(r.timeSpentSeconds ?? 0) / 60) },
  ]

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-semibold tracking-tight">Class reports</h1>
        <p className="text-sm text-slate-500">
          Reports are generated asynchronously on the server - queue one, then watch it finish.
        </p>
      </div>

      <section className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
        <div className="flex flex-wrap items-end gap-3">
          <label htmlFor="report-class" className="flex flex-col gap-1 text-xs text-slate-400">
            <span>Class</span>
            <select
              id="report-class"
              value={classId ?? ''}
              onChange={(e) => setClassId(Number(e.target.value))}
              className="min-w-56 rounded-lg border border-slate-700 bg-slate-900 px-3 py-2 text-sm text-slate-200"
            >
              {(classes.data ?? []).map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
          </label>
          <button
            type="button"
            onClick={createJob}
            disabled={submitting || classId === null}
            aria-busy={submitting}
            className="rounded-xl bg-gradient-to-r from-cyan-500 to-blue-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:from-cyan-400 hover:to-blue-500 disabled:opacity-40"
          >
            {submitting ? 'Queueing...' : 'Generate report'}
          </button>
          <button
            type="button"
            onClick={exportCsv}
            disabled={downloading || classId === null}
            aria-busy={downloading}
            className="rounded-xl border border-emerald-500/40 px-4 py-2.5 text-sm font-medium text-emerald-300 transition hover:bg-emerald-500/10 disabled:opacity-40"
          >
            {downloading ? 'Exporting...' : 'Download CSV'}
          </button>
        </div>
        {err && <div className="mt-4"><ErrorBanner error={new Error(err)} title="Report error" /></div>}
      </section>

      <section className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
        <h2 className="mb-3 text-sm font-semibold text-slate-200">Report jobs</h2>
        {loading && <SkeletonTable rows={3} cols={5} />}
        {!loading && jobs.length === 0 ? (
          <EmptyState icon="&#128203;" title="No reports yet" hint="Pick a class and generate your first report." />
        ) : (
          <DataTable columns={jobColumns} rows={jobs} rowKey={(j) => j.jobId} />
        )}
      </section>

      {active && (
        <section className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
          <h2 className="mb-3 text-sm font-semibold text-slate-200">
            {active.status === 'DONE' ? `Report rows (${active.rowCount})` : `Report ${active.status.toLowerCase()}`}
          </h2>
          {active.status === 'DONE' ? (
            <DataTable columns={rowColumns} rows={active.rows} rowKey={(r) => String(r.studentId ?? Math.random())} />
          ) : active.status === 'FAILED' ? (
            <ErrorBanner error={new Error(active.error ?? 'Report job failed')} title="Report failed" />
          ) : (
            <p className="text-sm text-slate-500">The server is computing this report - this page refreshes every 3 seconds.</p>
          )}
        </section>
      )}
    </div>
  )
}
