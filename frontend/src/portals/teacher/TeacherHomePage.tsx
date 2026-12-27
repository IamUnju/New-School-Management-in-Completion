import axios from 'axios'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { BookOpenCheck, CalendarCheck, ClipboardList, PenLine, Users } from 'lucide-react'
import { PageHeader } from '@/components/forms/PageHeader'
import { Badge } from '@/components/ui/badge'
import { StatCard, StatGrid } from '@/components/ui/stat-card'
import { useAuthStore } from '@/core/auth/authStore'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { formatDate, todayIso } from '@/core/utils/format'
import { useAssessments, useTeaching } from '@/features/examinations/hooks/useResultsQueries'
import type { Assessment, TeachingSubject } from '@/features/examinations/types'
import { useAcademicYears } from '@/features/school/hooks/useSchoolQueries'
import { useDefaultYearId } from '@/features/students/hooks/useDefaultYearId'
import { useMyTimetable } from '@/features/timetable/hooks/useTimetableQueries'
import { DayTimetable } from '@/features/portal/components/DayTimetable'
import { todayDayOfWeek } from '@/features/portal/components/days'
import { marksPending, toMark } from './teacherWork'
import { CardsSkeleton, LoadError, Notice, Section } from '@/features/portal/components/PortalBits'

/** The teacher's day: today's lessons, marks pending, assignments to mark and their classes. */
export default function TeacherHomePage() {
  const { t, i18n } = useTranslation()
  useDocumentTitle(t('portals.teacher.title'))
  const name = useAuthStore((state) => state.user?.displayName)
  const years = useAcademicYears()
  const yearId = useDefaultYearId()
  const year = years.data?.find((y) => y.id === yearId)
  const termId = year?.terms.find((x) => x.status === 'ACTIVE')?.id ?? year?.terms[0]?.id
  const timetable = useMyTimetable(true)
  const teaching = useTeaching(termId)
  const assessments = useAssessments(termId)
  const today = todayIso()
  const mine = (teaching.data ?? []).filter((s) => s.mine)
  const pending = marksPending(assessments.data ?? [], today)
  const marking = toMark(assessments.data ?? [])
  const todayDay = todayDayOfWeek()
  const lessonsToday = timetable.data?.cells.filter((c) => c.dayOfWeek === todayDay).length ?? 0
  const noTimetable = axios.isAxiosError(timetable.error) && [404, 422].includes(timetable.error.response?.status ?? 0)

  const classes = new Map<string, TeachingSubject[]>()
  mine.forEach((s) => classes.set(s.className ?? s.classId, [...(classes.get(s.className ?? s.classId) ?? []), s]))

  return (
    <div className="grid gap-6">
      <PageHeader title={t('portal.teacher.greeting', { name: name ?? '' })} description={formatDate(new Date(), i18n.language)} />
      <StatGrid>
        <StatCard icon={CalendarCheck} highlight label={t('portal.teacher.lessonsToday')} value={timetable.data ? lessonsToday : '—'} />
        <StatCard icon={PenLine} label={t('portal.teacher.marksPending')} value={assessments.data ? pending.length : '—'} />
        <StatCard icon={BookOpenCheck} label={t('portal.teacher.toMark')} value={assessments.data ? marking.length : '—'} />
        <StatCard icon={Users} label={t('portal.teacher.myClasses')} value={teaching.data ? classes.size : '—'} />
      </StatGrid>

      <div className="grid gap-4 lg:grid-cols-2">
        <Section title={t('portal.teacher.today')} action={<Link to="/admin/timetable" className="text-sm font-medium text-primary-strong">{t('portals.openPage')}</Link>}>
          {timetable.isPending && <CardsSkeleton count={2} />}
          {noTimetable && <Notice>{t('portal.timetable.notPublished')}</Notice>}
          {timetable.isError && !noTimetable && <LoadError error={timetable.error} />}
          {timetable.data && (
            <DayTimetable grid={timetable.data} fixedDay={todayDay}
                          describe={(c) => [c.subjectName ?? c.subjectCode, [c.className, c.roomName].filter(Boolean).join(' · ')]} />
          )}
        </Section>

        <Section title={t('portal.teacher.marksPending')} action={<Link to="/admin/marks" className="text-sm font-medium text-primary-strong">{t('portal.teacher.enterMarks')}</Link>}>
          {assessments.isPending && termId && <CardsSkeleton count={2} />}
          {assessments.data && pending.length === 0 && <p className="text-sm text-muted-foreground">{t('portal.teacher.allSubmitted')}</p>}
          <AssessmentList items={pending} />
        </Section>

        <Section title={t('portal.teacher.toMark')}>
          {assessments.data && marking.length === 0 && <p className="text-sm text-muted-foreground">{t('portal.teacher.nothingToMark')}</p>}
          <AssessmentList items={marking} showSubmissions />
        </Section>

        <Section title={t('portal.teacher.myClasses')} action={<Link to="/admin/attendance" className="text-sm font-medium text-primary-strong">{t('portal.teacher.takeAttendance')}</Link>}>
          {teaching.data && classes.size === 0 && <p className="text-sm text-muted-foreground">{t('portal.teacher.noClasses')}</p>}
          <ul className="grid gap-2">
            {[...classes.entries()].map(([className, subjects]) => (
              <li key={className} className="flex flex-wrap items-center gap-2 rounded-lg border p-3">
                <span className="mr-auto font-medium">{className}</span>
                {subjects.map((s) => <Badge key={s.classSubjectId} variant="outline">{s.subjectCode}</Badge>)}
              </li>
            ))}
          </ul>
        </Section>
      </div>
    </div>
  )
}

function AssessmentList({ items, showSubmissions }: { items: Assessment[]; showSubmissions?: boolean }) {
  const { t, i18n } = useTranslation()
  return (
    <ul className="grid gap-2">
      {items.slice(0, 8).map((a) => (
        <li key={a.id}>
          <Link to="/admin/marks" className="flex items-center gap-3 rounded-lg border p-3 hover:bg-muted/50">
            <ClipboardList className="size-4 shrink-0 text-muted-foreground" />
            <span className="min-w-0 flex-1">
              <span className="block truncate font-medium">{a.title}</span>
              <span className="block truncate text-xs text-muted-foreground">
                {a.className} · {a.subjectName}{a.dueDate ? ` · ${formatDate(a.dueDate, i18n.language)}` : ''}
              </span>
            </span>
            {showSubmissions
              ? <Badge variant="secondary">{t('portal.teacher.submissions', { count: a.submissions })}</Badge>
              : <Badge variant="outline">{a.marksEntered}</Badge>}
          </Link>
        </li>
      ))}
    </ul>
  )
}
