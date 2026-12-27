import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Badge } from '@/components/ui/badge'
import { Label } from '@/components/ui/label'
import { SimpleTable } from '@/components/ui/simple-table'
import { YearSelect } from '@/features/students/components/ClassSelect'
import { useDefaultYearId } from '@/features/students/hooks/useDefaultYearId'
import { useTeacherLoads } from '../hooks/useAcademicsQueries'

/** Each teacher's weekly periods against their maximum. */
export function TeachersTab() {
  const { t } = useTranslation()
  const defaultYear = useDefaultYearId()
  const [chosen, setChosen] = useState<string>()
  const yearId = chosen ?? defaultYear
  const loads = useTeacherLoads(yearId)
  return (
    <div className="grid gap-4">
      <div className="grid w-48 gap-1">
        <Label htmlFor="tlYear">{t('students.fields.academicYear')}</Label>
        <YearSelect id="tlYear" value={yearId} onChange={setChosen} />
      </div>
      <SimpleTable
        rows={loads.data} loading={loads.isLoading} rowKey={(l) => l.employeeId} empty={t('academics.teachers.empty')}
        columns={[
          {
            key: 'name', header: t('academics.teacher'),
            cell: (l) => <span><span className="block font-medium">{l.fullName}</span><span className="text-xs text-muted-foreground">{l.employeeNumber}</span></span>,
          },
          { key: 'spec', header: t('hr.fields.specialization'), cell: (l) => l.specialization ?? '—' },
          { key: 'subjects', header: t('academics.teachers.classSubjects'), cell: (l) => l.classSubjects },
          {
            key: 'load', header: t('academics.teachers.load'),
            cell: (l) => {
              const over = l.maxPeriodsPerWeek != null && l.assignedPeriods > l.maxPeriodsPerWeek
              const pct = l.maxPeriodsPerWeek ? Math.min(100, Math.round((l.assignedPeriods / l.maxPeriodsPerWeek) * 100)) : null
              return (
                <div className="grid min-w-36 gap-1">
                  <span className={over ? 'font-medium text-destructive' : ''}>
                    {l.assignedPeriods}{l.maxPeriodsPerWeek ? ` / ${l.maxPeriodsPerWeek}` : ''} {t('academics.teachers.perWeek')}
                  </span>
                  {pct != null && (
                    <div className="h-1.5 w-full rounded-full bg-muted">
                      <div className={`h-1.5 rounded-full ${over ? 'bg-destructive' : 'bg-primary'}`} style={{ width: `${pct}%` }} />
                    </div>
                  )}
                </div>
              )
            },
          },
          {
            key: 'status', header: t('students.fields.status'),
            cell: (l) => <Badge variant={l.status === 'ACTIVE' ? 'success' : 'secondary'}>{t(`hr.status.${l.status}`)}</Badge>,
          },
        ]}
      />
    </div>
  )
}
