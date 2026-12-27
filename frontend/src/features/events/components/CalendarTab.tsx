import { useMemo, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Ban, ChevronLeft, ChevronRight, MapPin, Pencil, Plus } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { cn } from '@/core/utils/cn'
import { formatDate, formatDateTime, todayIso } from '@/core/utils/format'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { useEventsMutation } from '../hooks/useEventsMutation'
import { eventsApi, type EventInput } from '../api/eventsApi'
import { EVENT_TYPES, type Audience, type CalendarItem, type SchoolEvent } from '../types'
import { AudienceBadges, AudiencePicker } from './AudiencePicker'

/** School time zone offset (Africa/Dar_es_Salaam has no daylight saving). */
const TZ = '+03:00'


const pad = (n: number) => String(n).padStart(2, '0')
const iso = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
/** Local wall-clock parts of an instant in the school's time zone. */
function schoolLocal(value: string) {
  const d = new Date(new Date(value).getTime() + 3 * 3600_000)
  return d.toISOString().slice(0, 16)
}

const KIND_STYLE: Record<CalendarItem['kind'], string> = {
  EVENT: 'bg-primary-soft text-primary-strong',
  HOLIDAY: 'bg-amber-100 text-amber-900 dark:bg-amber-900/40 dark:text-amber-100',
  EXAM: 'bg-sky-100 text-sky-900 dark:bg-sky-900/40 dark:text-sky-100',
}

/** Month view of events, holidays and examination days (agenda list on phones). */
export function CalendarTab() {
  const { t, i18n } = useTranslation()
  const { can } = usePermissions()
  const school = useSchoolKey()
  const [month, setMonth] = useState(() => { const d = new Date(); return new Date(d.getFullYear(), d.getMonth(), 1) })
  const [editing, setEditing] = useState<SchoolEvent | 'new' | null>(null)
  const [opened, setOpened] = useState<string>()
  const first = month
  const last = useMemo(() => new Date(month.getFullYear(), month.getMonth() + 1, 0), [month])
  const items = useQuery({
    queryKey: ['events', school, 'calendar', iso(first)],
    queryFn: () => eventsApi.calendar(iso(first), iso(last)),
    enabled: school !== 'none',
  })
  const days = useMemo(() => {
    const lead = (first.getDay() + 6) % 7 // weeks start on Monday
    const cells: (Date | null)[] = Array.from({ length: lead }, () => null)
    for (let d = 1; d <= last.getDate(); d++) cells.push(new Date(month.getFullYear(), month.getMonth(), d))
    while (cells.length % 7) cells.push(null)
    return cells
  }, [first, last, month])
  const on = (day: string) => (items.data ?? []).filter((x) => x.startDate <= day && (x.endDate ?? x.startDate) >= day)
  const today = todayIso()
  const weekdays = Array.from({ length: 7 }, (_, i) => new Date(2024, 0, 1 + i).toLocaleDateString(i18n.language, { weekday: 'short' }))
  const open = (x: CalendarItem) => x.kind === 'EVENT' && setOpened(x.id)
  const sorted = [...(items.data ?? [])].sort((a, b) => a.startDate.localeCompare(b.startDate))
  return (
    <section className="grid gap-3 rounded-2xl border bg-card p-4 shadow-[0_1px_3px_rgb(16_24_40/0.06)]">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-1">
          <Button size="icon" variant="outline" aria-label={t('common.previous')} onClick={() => setMonth(new Date(month.getFullYear(), month.getMonth() - 1, 1))}><ChevronLeft /></Button>
          <h2 className="min-w-40 text-center font-semibold capitalize">{month.toLocaleDateString(i18n.language, { month: 'long', year: 'numeric' })}</h2>
          <Button size="icon" variant="outline" aria-label={t('common.next')} onClick={() => setMonth(new Date(month.getFullYear(), month.getMonth() + 1, 1))}><ChevronRight /></Button>
        </div>
        <div className="flex flex-wrap items-center gap-2 text-xs">
          {(['EVENT', 'HOLIDAY', 'EXAM'] as const).map((k) => <span key={k} className={cn('rounded px-2 py-0.5', KIND_STYLE[k])}>{t(`events.kinds.${k}`)}</span>)}
          {can(Permissions.EVENTS_MANAGE) && <Button size="sm" onClick={() => setEditing('new')}><Plus /> {t('events.new')}</Button>}
        </div>
      </div>

      <div className="hidden md:block">
        <div className="grid grid-cols-7 gap-px overflow-hidden rounded-xl border bg-border text-sm">
          {weekdays.map((w) => <div key={w} className="bg-muted/60 px-2 py-1 text-xs font-medium text-muted-foreground">{w}</div>)}
          {days.map((d, i) => {
            const day = d ? iso(d) : ''
            return (
              <div key={i} className={cn('min-h-24 bg-card p-1', !d && 'bg-muted/30')}>
                {d && (
                  <>
                    <span className={cn('inline-flex size-6 items-center justify-center rounded-full text-xs', day === today && 'bg-primary text-primary-foreground')}>{d.getDate()}</span>
                    <ul className="grid gap-0.5">
                      {on(day).slice(0, 3).map((x) => (
                        <li key={`${x.kind}-${x.id}`}>
                          <button type="button" onClick={() => open(x)} title={x.title}
                                  className={cn('w-full truncate rounded px-1 text-left text-xs', KIND_STYLE[x.kind], x.status === 'CANCELLED' && 'line-through opacity-60')}>
                            {x.title}
                          </button>
                        </li>
                      ))}
                      {on(day).length > 3 && <li className="px-1 text-xs text-muted-foreground">+{on(day).length - 3}</li>}
                    </ul>
                  </>
                )}
              </div>
            )
          })}
        </div>
      </div>

      <ul className="grid gap-2 md:hidden">
        {sorted.length === 0 && <li className="text-sm text-muted-foreground">{t('events.nothingThisMonth')}</li>}
        {sorted.map((x) => (
          <li key={`${x.kind}-${x.id}`}>
            <button type="button" onClick={() => open(x)} className={cn('w-full rounded-xl p-3 text-left', KIND_STYLE[x.kind], x.status === 'CANCELLED' && 'opacity-60')}>
              <span className="block text-xs">{formatDate(x.startDate)}{x.endDate && x.endDate !== x.startDate ? ` – ${formatDate(x.endDate)}` : ''} · {t(`events.kinds.${x.kind}`)}</span>
              <span className={cn('font-medium', x.status === 'CANCELLED' && 'line-through')}>{x.title}</span>
              {x.location && <span className="block text-xs">{x.location}</span>}
            </button>
          </li>
        ))}
      </ul>

      {opened && <EventDialog id={opened} onClose={() => setOpened(undefined)} onEdit={(e) => { setOpened(undefined); setEditing(e) }} />}
      {editing && <EventForm event={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} />}
    </section>
  )
}

function EventDialog({ id, onClose, onEdit }: { id: string; onClose: () => void; onEdit: (e: SchoolEvent) => void }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const school = useSchoolKey()
  const event = useQuery({ queryKey: ['events', school, 'event', id], queryFn: () => eventsApi.get(id) })
  const cancel = useEventsMutation(() => eventsApi.cancel(id), 'events.cancelled')
  const e = event.data
  return (
    <Dialog open onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="max-h-[90svh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>{e?.title ?? '…'}</DialogTitle>
          {e && <DialogDescription>{t(`events.types.${e.type}`, { defaultValue: e.type })} · {e.allDay ? formatDate(e.start) : formatDateTime(e.start)}{e.end ? ` – ${e.allDay ? formatDate(e.end) : formatDateTime(e.end)}` : ''}</DialogDescription>}
        </DialogHeader>
        {e && (
          <div className="grid gap-3 text-sm">
            {e.status === 'CANCELLED' && <Badge variant="destructive" className="justify-self-start">{t('events.statusCancelled')}</Badge>}
            {e.location && <p className="flex items-center gap-1"><MapPin className="size-4" /> {e.location}</p>}
            {e.description && <p className="whitespace-pre-line">{e.description}</p>}
            <AudienceBadges audiences={e.audiences} />
            {e.notifyParents && <p className="text-xs text-muted-foreground">{t('events.parentsNotified')}</p>}
            {e.participants.length > 0 && (
              <ul className="grid gap-1">
                {e.participants.map((p) => <li key={p.userId} className="flex justify-between"><span>{p.name}</span><Badge variant="outline">{t(`events.participant.${p.status}`)}</Badge></li>)}
              </ul>
            )}
            <p className="text-xs text-muted-foreground">{e.createdByName} · {formatDateTime(e.createdAt)}</p>
            {can(Permissions.EVENTS_MANAGE) && e.status === 'SCHEDULED' && (
              <div className="flex flex-wrap gap-2">
                <Button size="sm" variant="outline" onClick={() => onEdit(e)}><Pencil /> {t('common.edit')}</Button>
                <Button size="sm" variant="ghost" disabled={cancel.isPending} onClick={async () => { await cancel.mutateAsync(undefined); onClose() }}><Ban /> {t('events.cancel')}</Button>
              </div>
            )}
          </div>
        )}
      </DialogContent>
    </Dialog>
  )
}

function EventForm({ event, onClose }: { event?: SchoolEvent; onClose: () => void }) {
  const { t } = useTranslation()
  const [title, setTitle] = useState(event?.title ?? '')
  const [type, setType] = useState(event?.type ?? 'MEETING')
  const [allDay, setAllDay] = useState(event?.allDay ?? false)
  const [start, setStart] = useState(event ? schoolLocal(event.start) : `${todayIso()}T08:00`)
  const [end, setEnd] = useState(event?.end ? schoolLocal(event.end) : '')
  const [location, setLocation] = useState(event?.location ?? '')
  const [description, setDescription] = useState(event?.description ?? '')
  const [notifyParents, setNotifyParents] = useState(event?.notifyParents ?? false)
  const [audiences, setAudiences] = useState<Audience[]>(event?.audiences ?? [{ type: 'ALL' }])
  const toInstant = (v: string, endOfDay = false) => (allDay ? `${v.slice(0, 10)}T${endOfDay ? '23:59' : '00:00'}:00${TZ}` : `${v}:00${TZ}`)
  const body = (): EventInput => ({
    title: title.trim(), type, allDay, start: toInstant(start), end: end ? toInstant(end, true) : undefined,
    location: location || undefined, description: description || undefined, notifyParents, audiences,
  })
  const save = useEventsMutation(() => (event ? eventsApi.update(event.id, body()) : eventsApi.create(body())))
  const valid = title.trim() && start && audiences.length > 0 && (!end || end >= start)
  return (
    <FormDialog open wide onOpenChange={(o) => !o && onClose()} title={event ? t('events.edit') : t('events.new')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="evTitle" label={t('events.title')} className="sm:col-span-2"><Input id="evTitle" value={title} maxLength={200} onChange={(e) => setTitle(e.target.value)} required /></FormField>
        <FormField id="evType" label={t('events.type')}>
          <Select id="evType" value={type} onChange={(e) => setType(e.target.value)}>
            {EVENT_TYPES.map((x) => <option key={x} value={x}>{t(`events.types.${x}`)}</option>)}
          </Select>
        </FormField>
        <FormField id="evLoc" label={t('events.location')}><Input id="evLoc" value={location} maxLength={200} onChange={(e) => setLocation(e.target.value)} /></FormField>
        <label className="flex items-center gap-2 text-sm sm:col-span-2"><Checkbox checked={allDay} onChange={(e) => setAllDay(e.target.checked)} /> {t('events.allDay')}</label>
        <FormField id="evStart" label={t('events.start')}>
          <Input id="evStart" type={allDay ? 'date' : 'datetime-local'} value={allDay ? start.slice(0, 10) : start}
                 onChange={(e) => setStart(allDay ? `${e.target.value}T00:00` : e.target.value)} required />
        </FormField>
        <FormField id="evEnd" label={t('events.end')}>
          <Input id="evEnd" type={allDay ? 'date' : 'datetime-local'} value={allDay ? end.slice(0, 10) : end}
                 onChange={(e) => setEnd(e.target.value ? (allDay ? `${e.target.value}T23:59` : e.target.value) : '')} />
        </FormField>
        <FormField id="evDesc" label={t('events.description')} className="sm:col-span-2">
          <Textarea id="evDesc" rows={3} maxLength={4000} value={description} onChange={(e) => setDescription(e.target.value)} />
        </FormField>
      </div>
      <FormField id="evAud" label={t('events.audience.label')}><AudiencePicker value={audiences} onChange={setAudiences} /></FormField>
      <label className="flex items-center gap-2 text-sm"><Checkbox checked={notifyParents} onChange={(e) => setNotifyParents(e.target.checked)} /> {t('events.notifyParents')}</label>
    </FormDialog>
  )
}
