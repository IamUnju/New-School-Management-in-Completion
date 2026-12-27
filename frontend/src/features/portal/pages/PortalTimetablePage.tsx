import axios from 'axios'
import { useTranslation } from 'react-i18next'
import { PageHeader } from '@/components/forms/PageHeader'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { DayTimetable } from '../components/DayTimetable'
import { CardsSkeleton, ChildSwitcher, LoadError, NoChildren, Notice } from '../components/PortalBits'
import { useChildTimetable, useSelectedChild } from '../hooks/usePortalQueries'

/** The published weekly timetable of the child's class, one day at a time. */
export default function PortalTimetablePage() {
  const { t } = useTranslation()
  useDocumentTitle(t('portal.links.timetable'))
  const { children, list, selected, selectChild } = useSelectedChild()
  const grid = useChildTimetable(selected?.studentId)
  const notPublished = axios.isAxiosError(grid.error) && grid.error.response?.status === 404
  return (
    <div className="grid gap-4">
      <PageHeader title={t('portal.links.timetable')} description={selected?.className ?? undefined} />
      <ChildSwitcher list={list} selectedId={selected?.studentId} onSelect={selectChild} />
      {children.isSuccess && list.length === 0 && <NoChildren />}
      {grid.isPending && selected && <CardsSkeleton />}
      {notPublished && <Notice>{t('portal.timetable.notPublished')}</Notice>}
      {grid.isError && !notPublished && <LoadError error={grid.error} />}
      {grid.data && <DayTimetable grid={grid.data} />}
    </div>
  )
}
