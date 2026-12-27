import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import { PageHeader } from '@/components/forms/PageHeader'
import { Button } from '@/components/ui/button'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { SCHOOL_TIMEZONE } from '@/core/constants'
import { formatDate, todayIso } from '@/core/utils/format'
import { CalendarList } from '../components/CalendarList'
import { CardsSkeleton, ChildSwitcher, LoadError, NoChildren, Section } from '../components/PortalBits'
import { useChildAnnouncements, useChildCalendar, useSelectedChild } from '../hooks/usePortalQueries'

function monthRange(offset: number) {
  const [y, m] = todayIso().split('-').map(Number)
  const first = new Date(Date.UTC(y, m - 1 + offset, 1))
  const last = new Date(Date.UTC(y, m + offset, 0))
  const iso = (d: Date) => d.toISOString().slice(0, 10)
  return { from: iso(first), to: iso(last), first }
}

/** Announcements, then the month's events, holidays and the class's examination papers. */
export default function PortalEventsPage() {
  const { t, i18n } = useTranslation()
  useDocumentTitle(t('portal.events.title'))
  const { children, list, selected, selectChild } = useSelectedChild()
  const [offset, setOffset] = useState(0)
  const range = useMemo(() => monthRange(offset), [offset])
  const calendar = useChildCalendar(selected?.studentId, range.from, range.to)
  const announcements = useChildAnnouncements(selected?.studentId)
  const monthName = new Intl.DateTimeFormat(i18n.language, { month: 'long', year: 'numeric', timeZone: 'UTC' }).format(range.first)

  return (
    <div className="grid gap-4">
      <PageHeader title={t('portal.events.title')} description={selected?.fullName} />
      <ChildSwitcher list={list} selectedId={selected?.studentId} onSelect={selectChild} />
      {children.isSuccess && list.length === 0 && <NoChildren />}
      {announcements.data && announcements.data.length > 0 && (
        <Section title={t('portal.events.announcements')}>
          <ul className="grid gap-2">
            {announcements.data.map((a) => (
              <li key={a.id} className="rounded-lg border-l-4 border-primary bg-muted/40 p-3">
                <p className="font-medium">{a.title}</p>
                <p className="whitespace-pre-line text-sm">{a.content}</p>
                {a.publishedAt && <p className="mt-1 text-xs text-muted-foreground">{formatDate(a.publishedAt, i18n.language)}</p>}
              </li>
            ))}
          </ul>
        </Section>
      )}
      <Section
        title={monthName}
        action={
          <div className="flex gap-1">
            <Button variant="ghost" size="icon" onClick={() => setOffset((o) => o - 1)} aria-label={t('common.previous')}><ChevronLeft /></Button>
            <Button variant="ghost" size="icon" onClick={() => setOffset((o) => o + 1)} aria-label={t('common.next')}><ChevronRight /></Button>
          </div>
        }
      >
        {calendar.isPending && selected && <CardsSkeleton count={2} />}
        {calendar.isError && <LoadError error={calendar.error} />}
        {calendar.data && <CalendarList items={calendar.data} />}
      </Section>
      <p className="text-center text-xs text-muted-foreground">{t('portal.events.timezone', { zone: SCHOOL_TIMEZONE })}</p>
    </div>
  )
}
