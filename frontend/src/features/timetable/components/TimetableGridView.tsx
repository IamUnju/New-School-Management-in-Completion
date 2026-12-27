import { useTranslation } from 'react-i18next'
import { cn } from '@/core/utils/cn'
import type { GridCell, TimetableGrid } from '../types'

const DAY_KEYS = ['', 'mon', 'tue', 'wed', 'thu', 'fri', 'sat', 'sun']

/** Rows are periods, columns are days. Cells are buttons when {@code onCellClick} is given. */
export function TimetableGridView({ grid, onCellClick }: { grid: TimetableGrid; onCellClick?: (cell: GridCell) => void }) {
  const { t } = useTranslation()
  const byKey = new Map<string, GridCell[]>()
  grid.cells.forEach((c) => {
    const key = `${c.dayOfWeek}:${c.periodId}`
    byKey.set(key, [...(byKey.get(key) ?? []), c])
  })
  const describe = (c: GridCell) => {
    if (grid.view === 'TEACHER') return [c.subjectCode ?? c.subjectName, c.className, c.roomName]
    if (grid.view === 'ROOM') return [c.subjectCode ?? c.subjectName, c.className, c.teacherName]
    return [c.subjectName, c.teacherName, c.roomName]
  }
  return (
    <div className="min-w-0 overflow-x-auto rounded-xl border bg-card">
      <table className="w-full min-w-[720px] table-fixed border-collapse text-sm">
        <thead className="bg-muted/40">
          <tr>
            <th className="w-28 border-b px-2 py-2 text-left font-medium text-muted-foreground">{t('timetable.period')}</th>
            {grid.days.map((d) => <th key={d} className="border-b px-2 py-2 text-left font-medium">{t(`timetable.days.${DAY_KEYS[d]}`)}</th>)}
          </tr>
        </thead>
        <tbody>
          {grid.rows.map((row) => (
            <tr key={row.periodId} className={row.breakPeriod ? 'bg-muted/40 text-muted-foreground' : ''}>
              <td className="border-b px-2 py-2 align-top">
                <span className="block font-medium">{row.name}</span>
                <span className="text-xs text-muted-foreground">{row.startTime.slice(0, 5)}–{row.endTime.slice(0, 5)}</span>
              </td>
              {grid.days.map((d) => {
                const cells = byKey.get(`${d}:${row.periodId}`) ?? []
                return (
                  <td key={d} className="border-b border-l px-1 py-1 align-top">
                    {cells.map((c) => {
                      const [main, second, third] = describe(c)
                      const body = (
                        <>
                          <span className="block truncate font-medium">{main}</span>
                          {second && <span className="block truncate text-xs">{second}</span>}
                          {third && <span className="block truncate text-xs text-muted-foreground">{third}</span>}
                        </>
                      )
                      return onCellClick ? (
                        <button key={c.entryId} type="button" onClick={() => onCellClick(c)}
                                className={cn('mb-1 block w-full rounded-md bg-primary/10 px-2 py-1 text-left hover:bg-primary/20 focus-visible:outline-2')}>
                          {body}
                        </button>
                      ) : (
                        <div key={c.entryId} className="mb-1 rounded-md bg-primary/10 px-2 py-1">{body}</div>
                      )
                    })}
                  </td>
                )
              })}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
