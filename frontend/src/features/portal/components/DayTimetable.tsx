import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Coffee } from 'lucide-react'
import { todayDayOfWeek } from './days'
import { cn } from '@/core/utils/cn'
import type { GridCell, TimetableGrid } from '@/features/timetable/types'

const DAY_KEYS = ['', 'mon', 'tue', 'wed', 'thu', 'fri', 'sat', 'sun']

/**
 * One day of a weekly timetable as a list (phones): day pills, then the periods of that day. A whole week grid is
 * too wide for small screens. {@code describe} decides what each lesson shows (subject + teacher for a class, subject
 * + class for a teacher).
 */
export function DayTimetable({ grid, describe, fixedDay }: {
  grid: TimetableGrid
  describe?: (cell: GridCell) => [string | undefined, string | undefined]
  /** Show only this day, without day pills (e.g. "today" on a home page). */
  fixedDay?: number
}) {
  const { t } = useTranslation()
  const today = todayDayOfWeek()
  const [day, setDay] = useState(() => fixedDay ?? (grid.days.includes(today) ? today : grid.days[0] ?? 1))
  const shownDay = fixedDay ?? day
  const label = describe ?? ((c: GridCell) => [c.subjectName ?? c.subjectCode, [c.teacherName, c.roomName].filter(Boolean).join(' · ')])
  const cells = grid.cells.filter((c) => c.dayOfWeek === shownDay)
  const rows = grid.rows.filter((row) => row.breakPeriod || cells.some((c) => c.periodId === row.periodId))

  return (
    <div className="grid gap-3">
      {fixedDay === undefined && (
        <div role="tablist" className="flex gap-1 overflow-x-auto">
          {grid.days.map((d) => (
            <button
              key={d}
              type="button"
              role="tab"
              aria-selected={d === shownDay}
              onClick={() => setDay(d)}
              className={cn(
                'shrink-0 rounded-lg border px-3 py-1.5 text-sm font-medium',
                d === shownDay ? 'border-primary bg-primary text-primary-foreground' : 'bg-card text-muted-foreground',
                d === today && d !== shownDay && 'border-primary/50',
              )}
            >
              {t(`timetable.days.${DAY_KEYS[d]}`)}
            </button>
          ))}
        </div>
      )}
      {cells.length === 0 ? (
        <p className="py-4 text-center text-sm text-muted-foreground">{t('portal.timetable.noLessons')}</p>
      ) : (
        <ol className="grid gap-2">
          {rows.map((row) => {
            const lessons = cells.filter((c) => c.periodId === row.periodId)
            if (row.breakPeriod) {
              return (
                <li key={row.periodId} className="flex items-center gap-2 rounded-lg bg-muted/50 px-3 py-1.5 text-xs text-muted-foreground">
                  <Coffee className="size-3.5" /> {row.name} · {row.startTime.slice(0, 5)}–{row.endTime.slice(0, 5)}
                </li>
              )
            }
            return lessons.map((c) => {
              const [main, second] = label(c)
              return (
                <li key={c.entryId} className="flex items-center gap-3 rounded-lg border bg-card px-3 py-2">
                  <span className="w-14 shrink-0 text-xs tabular-nums text-muted-foreground">
                    {row.startTime.slice(0, 5)}<br />{row.endTime.slice(0, 5)}
                  </span>
                  <span className="min-w-0">
                    <span className="block truncate font-medium">{main}</span>
                    {second && <span className="block truncate text-xs text-muted-foreground">{second}</span>}
                  </span>
                </li>
              )
            })
          })}
        </ol>
      )}
    </div>
  )
}
