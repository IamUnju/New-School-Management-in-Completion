import { useTranslation } from 'react-i18next'
import { PageHeader } from '@/components/forms/PageHeader'
import { Badge } from '@/components/ui/badge'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { formatDate } from '@/core/utils/format'
import { CardsSkeleton, ChildSwitcher, LoadError, NoChildren, Notice } from '../components/PortalBits'
import { useChildAssignments, useSelectedChild } from '../hooks/usePortalQueries'

/** A parent's read-only view of the child's assignments and tests this term: due dates, hand-in and marks. */
export default function PortalAssignmentsPage() {
  const { t, i18n } = useTranslation()
  useDocumentTitle(t('portal.links.assignments'))
  const { children, list, selected, selectChild } = useSelectedChild()
  const assignments = useChildAssignments(selected?.studentId)
  return (
    <div className="grid gap-4">
      <PageHeader title={t('portal.links.assignments')} description={selected?.fullName} />
      <ChildSwitcher list={list} selectedId={selected?.studentId} onSelect={selectChild} />
      {children.isSuccess && list.length === 0 && <NoChildren />}
      {assignments.isPending && selected && <CardsSkeleton />}
      {assignments.isError && <LoadError error={assignments.error} />}
      {assignments.data?.length === 0 && <Notice>{t('assignments.none')}</Notice>}
      <ul className="grid gap-3">
        {assignments.data?.map((a) => {
          const marked = a.markStatus !== undefined && a.markStatus !== null
          return (
            <li key={a.assessmentId} className="grid gap-1 rounded-xl border bg-card p-4">
              <div className="flex items-start justify-between gap-2">
                <span className="min-w-0">
                  <span className="block font-semibold">{a.title}</span>
                  <span className="text-xs text-muted-foreground">{a.subjectName} · {a.typeName}</span>
                </span>
                {marked ? (
                  <Badge variant="success">
                    {a.markStatus === 'ABSENT' || a.markStatus === 'EXEMPT'
                      ? t(`marks.kind.${a.markStatus}`)
                      : a.competencyGrade ?? `${Number(a.marks)}/${Number(a.maximumMarks)}`}
                  </Badge>
                ) : a.turnedInAt ? (
                  <Badge variant="secondary">{t('portal.assignments.handedIn')}</Badge>
                ) : (
                  <Badge variant={a.open ? 'outline' : 'destructive'}>{t(a.open ? 'portal.assignments.open' : 'portal.assignments.notHandedIn')}</Badge>
                )}
              </div>
              {a.dueDate && <p className="text-sm">{t('portal.assignments.due', { date: formatDate(a.dueDate, i18n.language) })}</p>}
              {a.teacherComment && <p className="rounded-lg bg-muted/50 p-2 text-sm">{a.teacherComment}</p>}
            </li>
          )
        })}
      </ul>
    </div>
  )
}
