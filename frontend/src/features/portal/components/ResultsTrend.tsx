import { lazy, Suspense, useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Skeleton } from '@/components/ui/skeleton'
import { MAX_SERIES } from '@/components/charts/series'
import type { ReportCard } from '@/features/examinations/types'
import { cn } from '@/core/utils/cn'

const TrendLineChart = lazy(() => import('@/components/charts/TrendLineChart'))
const MultiLineChart = lazy(() => import('@/components/charts/MultiLineChart'))

const pct = (v: number) => `${Math.round(v)}%`

/**
 * X label of a published report card, oldest on the left. The examination name ("Terminal 2027") is unique across
 * terms and years; a term name alone ("Term 1") repeats every year.
 */
function cardLabel(card: Pick<ReportCard, 'termName' | 'examinationName'>) {
  return card.examinationName || card.termName
}

function toNumber(value: unknown): number | null {
  if (value === null || value === undefined || value === '') return null
  const n = Number(value)
  return Number.isNaN(n) ? null : n
}

/**
 * Performance across terms and years: the overall average, or chosen subjects side by side (one y-axis, 0–100 %).
 * Competency report cards (pre-primary) have no percentages and show no chart.
 */
export function ResultsTrend({ cards }: { cards: ReportCard[] }) {
  const { t } = useTranslation()
  const ordered = useMemo(() => [...cards].filter((c) => c.gradingType === 'PERCENTAGE').reverse(), [cards])
  const subjects = useMemo(() => {
    const seen = new Map<string, string>()
    ordered.forEach((c) => c.subjectLines.forEach((l) => seen.set(l.subjectId, l.subjectName ?? l.subjectCode ?? '')))
    return [...seen.entries()].map(([key, label]) => ({ key, label }))
  }, [ordered])
  const [mode, setMode] = useState<'overall' | 'subjects'>('overall')
  const [chosen, setChosen] = useState<string[]>([])
  const picked = chosen.length > 0 ? chosen : subjects.slice(0, 4).map((s) => s.key)

  if (ordered.length < 2) {
    return <p className="text-sm text-muted-foreground">{t('portal.results.trendNeedsTwo')}</p>
  }
  const overall = ordered.map((c) => ({ label: cardLabel(c), value: toNumber(c.average) ?? 0 }))
  const bySubject = ordered.map((c) => {
    const row: Record<string, string | number | null> = { label: cardLabel(c) }
    picked.forEach((id) => {
      row[id] = toNumber(c.subjectLines.find((l) => l.subjectId === id)?.percentage)
    })
    return row
  })
  const toggle = (id: string) => setChosen((current) => {
    const base = current.length > 0 ? current : picked
    if (base.includes(id)) return base.filter((x) => x !== id)
    return base.length >= MAX_SERIES ? base : [...base, id]
  })

  return (
    <div className="grid gap-3">
      <div className="flex gap-1" role="tablist">
        {(['overall', 'subjects'] as const).map((m) => (
          <button key={m} type="button" role="tab" aria-selected={mode === m} onClick={() => setMode(m)}
                  className={cn('rounded-lg border px-3 py-1 text-xs font-medium', mode === m ? 'border-primary bg-primary text-primary-foreground' : 'bg-card text-muted-foreground')}>
            {t(`portal.results.trend.${m}`)}
          </button>
        ))}
      </div>
      <Suspense fallback={<Skeleton className="h-60 w-full" />}>
        {mode === 'overall'
          ? <TrendLineChart data={overall} valueFormatter={pct} />
          : <MultiLineChart data={bySubject} series={subjects.filter((s) => picked.includes(s.key))} yDomain={[0, 100]} valueFormatter={pct} />}
      </Suspense>
      {mode === 'subjects' && (
        <div className="flex flex-wrap gap-1.5">
          {subjects.map((s) => (
            <button key={s.key} type="button" aria-pressed={picked.includes(s.key)} onClick={() => toggle(s.key)}
                    className={cn('rounded-full border px-2.5 py-0.5 text-xs', picked.includes(s.key) ? 'border-primary bg-primary-soft text-primary-strong' : 'text-muted-foreground')}>
              {s.label}
            </button>
          ))}
          <p className="w-full text-xs text-muted-foreground">{t('portal.results.trend.pickHint', { max: MAX_SERIES })}</p>
        </div>
      )}
    </div>
  )
}
