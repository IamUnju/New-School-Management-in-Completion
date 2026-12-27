import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { CheckCheck, Save } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { PageHeader } from '@/components/forms/PageHeader'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { cn } from '@/core/utils/cn'
import { todayIso } from '@/core/utils/format'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { studentsApi } from '../api/studentsApi'
import { useRegister } from '../hooks/useStudentQueries'
import { useStudentMutation } from '../hooks/useStudentMutation'
import { ClassSelect, YearSelect } from '../components/ClassSelect'
import { useDefaultYearId } from '../hooks/useDefaultYearId'
import { Stat } from '../components/StudentBits'
import { ATTENDANCE_STATUSES, type AttendanceRegister, type AttendanceStatus } from '../types'

const statusStyle: Record<AttendanceStatus, string> = {
  PRESENT: 'bg-success text-white border-success',
  ABSENT: 'bg-destructive text-white border-destructive',
  LATE: 'bg-amber-500 text-white border-amber-500',
  EXCUSED: 'bg-sky-600 text-white border-sky-600',
}

export default function AttendancePage() {
  const { t } = useTranslation()
  useDocumentTitle(t('students.attendance.title'))
  const defaultYear = useDefaultYearId()
  const [chosenYear, setChosenYear] = useState<string>()
  const [classId, setClassId] = useState('')
  const [date, setDate] = useState(todayIso())
  const yearId = chosenYear ?? defaultYear
  const register = useRegister(classId || undefined, date)
  return (
    <div className="grid gap-6">
      <PageHeader title={t('students.attendance.title')} description={t('students.attendance.intro')} />
      <SchoolRequired>
        <div className="grid gap-3 sm:grid-cols-3">
          <div className="grid gap-1">
            <Label htmlFor="atYear">{t('students.fields.academicYear')}</Label>
            <YearSelect id="atYear" value={yearId} onChange={(value) => { setChosenYear(value); setClassId('') }} />
          </div>
          <div className="grid gap-1">
            <Label htmlFor="atClass">{t('students.fields.class')}</Label>
            <ClassSelect id="atClass" yearId={yearId} value={classId} onChange={setClassId} />
          </div>
          <div className="grid gap-1">
            <Label htmlFor="atDate">{t('students.fields.date')}</Label>
            <Input id="atDate" type="date" max={todayIso()} value={date} onChange={(e) => setDate(e.target.value)} />
          </div>
        </div>
        {!classId ? <p className="text-muted-foreground">{t('students.attendance.chooseClass')}</p>
          : register.data ? <RegisterSheet key={`${register.data.classId}-${register.data.date}-${register.dataUpdatedAt}`} register={register.data} />
            : <p className="text-muted-foreground">{register.isError ? t('common.failed') : t('common.pleaseWait')}</p>}
      </SchoolRequired>
    </div>
  )
}

/** One row per student; tapping a status marks it. Changes stay local until saved. */
function RegisterSheet({ register }: { register: AttendanceRegister }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const canTake = can(Permissions.ATTENDANCE_TAKE) && register.canTake
  const [marks, setMarks] = useState<Record<string, AttendanceStatus | undefined>>(() =>
    Object.fromEntries(register.entries.map((e) => [e.studentId, e.status])))
  const save = useStudentMutation(() => studentsApi.saveRegister({
    classId: register.classId, date: register.date,
    entries: Object.entries(marks).filter((entry): entry is [string, AttendanceStatus] => Boolean(entry[1]))
      .map(([studentId, status]) => ({ studentId, status })),
  }), 'students.attendance.saved')
  const counts = useMemo(() => {
    const values = Object.values(marks)
    return Object.fromEntries(ATTENDANCE_STATUSES.map((s) => [s, values.filter((v) => v === s).length])) as Record<AttendanceStatus, number>
  }, [marks])
  const unmarked = register.entries.length - Object.values(marks).filter(Boolean).length
  const dirty = register.entries.some((e) => e.status !== marks[e.studentId])

  if (register.entries.length === 0) return <p className="text-muted-foreground">{t('students.attendance.empty')}</p>
  return (
    <div className="grid gap-4">
      {!register.canTake && can(Permissions.ATTENDANCE_TAKE) && (
        <p className="rounded-md bg-muted px-3 py-2 text-sm text-muted-foreground">{t('students.attendance.notClassTeacher')}</p>
      )}
      <div className="grid grid-cols-3 gap-2 sm:grid-cols-6">
        <Stat label={t('students.attendance.total')} value={register.entries.length} />
        <Stat label={t('students.attendanceStatus.PRESENT')} value={counts.PRESENT} tone="good" />
        <Stat label={t('students.attendanceStatus.ABSENT')} value={counts.ABSENT} tone="bad" />
        <Stat label={t('students.attendanceStatus.LATE')} value={counts.LATE} tone="warn" />
        <Stat label={t('students.attendanceStatus.EXCUSED')} value={counts.EXCUSED} />
        <Stat label={t('students.attendance.unmarked')} value={unmarked} />
      </div>
      {canTake && (
        <div className="flex flex-wrap gap-2">
          <Button variant="outline" onClick={() => setMarks((current) => Object.fromEntries(register.entries.map((e) =>
            [e.studentId, current[e.studentId] ?? 'PRESENT'])))}>
            <CheckCheck /> {t('students.attendance.markRestPresent')}
          </Button>
        </div>
      )}
      <Card>
        <CardContent className="divide-y p-0">
          {register.entries.map((entry, index) => (
            <div key={entry.studentId} className="flex flex-wrap items-center gap-3 px-4 py-3">
              <span className="w-6 text-sm text-muted-foreground">{index + 1}</span>
              <div className="min-w-40 flex-1">
                <p className="font-medium">{entry.fullName}</p>
                <p className="text-xs text-muted-foreground">{entry.admissionNumber}</p>
              </div>
              <div className="flex gap-1" role="radiogroup" aria-label={entry.fullName}>
                {ATTENDANCE_STATUSES.map((status) => (
                  <button key={status} type="button" role="radio" aria-checked={marks[entry.studentId] === status}
                          disabled={!canTake} title={t(`students.attendanceStatus.${status}`)}
                          onClick={() => setMarks((current) => ({ ...current, [entry.studentId]: status }))}
                          className={cn('h-10 min-w-10 rounded-md border px-2 text-sm font-semibold transition-colors disabled:opacity-60',
                            marks[entry.studentId] === status ? statusStyle[status] : 'bg-background hover:bg-muted')}>
                    {t(`students.attendanceShort.${status}`)}
                  </button>
                ))}
              </div>
            </div>
          ))}
        </CardContent>
      </Card>
      {canTake && (
        <div className="sticky bottom-2 flex justify-end">
          <Button size="lg" disabled={save.isPending || !dirty} onClick={() => save.mutate(undefined)}>
            <Save /> {save.isPending ? t('common.pleaseWait') : t('students.attendance.save')}
          </Button>
        </div>
      )}
    </div>
  )
}
