import { useTranslation } from 'react-i18next'
import { CalendarDays, PartyPopper, ScrollText, type LucideIcon } from 'lucide-react'
import { SCHOOL_TIMEZONE } from '@/core/constants'
import { cn } from '@/core/utils/cn'
import type { CalendarKind, PortalCalendarItem } from '../types'

const ICONS: Record<CalendarKind, LucideIcon> = { EVENT: CalendarDays, HOLIDAY: PartyPopper, EXAM: ScrollText }

function dayParts(date: string, locale: string) {
  const d = new Date(`${date}T12:00:00+03:00`)
  return {
    day: new Intl.DateTimeFormat(locale, { day: 'numeric', timeZone: SCHOOL_TIMEZONE }).format(d),
    month: new Intl.DateTimeFormat(locale, { month: 'short', timeZone: SCHOOL_TIMEZONE }).format(d),
    weekday: new Intl.DateTimeFormat(locale, { weekday: 'short', timeZone: SCHOOL_TIMEZONE }).format(d),
  }
}

function time(value: string | undefined, locale: string) {
  if (!value) return null
  return new Intl.DateTimeFormat(locale, { timeStyle: 'short', timeZone: SCHOOL_TIMEZONE }).format(new Date(value))
}

/** Events, holidays and exam papers as a date list; the kind is shown by icon and word, not colour alone. */
export function CalendarList({ items, compact }: { items: PortalCalendarItem[]; compact?: boolean }) {
  const { t, i18n } = useTranslation()
  if (items.length === 0) return <p className="py-2 text-sm text-muted-foreground">{t('portal.events.nothing')}</p>
  return (
    <ol className="grid gap-2">
      {items.map((item) => {
        const parts = dayParts(item.startDate, i18n.language)
        const Icon = ICONS[item.kind]
        const from = item.allDay ? null : time(item.start, i18n.language)
        const to = item.allDay ? null : time(item.end, i18n.language)
        const multiDay = item.endDate && item.endDate !== item.startDate
        return (
          <li key={`${item.kind}-${item.id}`} className={cn('flex items-center gap-3 rounded-lg border bg-card', compact ? 'p-2' : 'p-3')}>
            <span className="flex w-12 shrink-0 flex-col items-center rounded-lg bg-primary-soft py-1 text-primary-strong">
              <span className="text-[10px] uppercase leading-none">{parts.weekday}</span>
              <span className="text-lg font-bold leading-tight">{parts.day}</span>
              <span className="text-[10px] uppercase leading-none">{parts.month}</span>
            </span>
            <span className="min-w-0 flex-1">
              <span className="block truncate font-medium">{item.title}</span>
              <span className="flex items-center gap-1 text-xs text-muted-foreground">
                <Icon className="size-3.5 shrink-0" />
                {t(`portal.events.kind.${item.kind}`)}
                {from && ` · ${from}${to ? `–${to}` : ''}`}
                {multiDay && ` · ${t('portal.events.until', { date: dayParts(item.endDate!, i18n.language).day + ' ' + dayParts(item.endDate!, i18n.language).month })}`}
                {item.location && ` · ${item.location}`}
              </span>
            </span>
          </li>
        )
      })}
    </ol>
  )
}
