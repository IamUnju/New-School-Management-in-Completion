import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Pencil, Plus, Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate } from '@/core/utils/format'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { eventsApi } from '../api/eventsApi'
import type { Holiday } from '../types'
import { useEventsMutation } from '../hooks/useEventsMutation'

/** Public holidays and school breaks (shown on calendars and skipped by attendance). */
export function HolidaysTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const school = useSchoolKey()
  const manage = can(Permissions.EVENTS_MANAGE)
  const holidays = useQuery({ queryKey: ['events', school, 'holidays'], queryFn: eventsApi.holidays, enabled: school !== 'none' })
  const remove = useEventsMutation((id: string) => eventsApi.deleteHoliday(id), 'common.deleted')
  const [editing, setEditing] = useState<Holiday | 'new' | null>(null)
  return (
    <section className="grid gap-3 rounded-2xl border bg-card p-4">
      {manage && <Button size="sm" className="justify-self-start" onClick={() => setEditing('new')}><Plus /> {t('events.holidays.new')}</Button>}
      <SimpleTable rows={holidays.data} loading={holidays.isLoading} rowKey={(h) => h.id} empty={t('events.holidays.empty')} columns={[
        { key: 'name', header: t('events.holidays.name'), cell: (h) => <span className="font-medium">{h.name}</span> },
        { key: 'dates', header: t('events.holidays.dates'), cell: (h) => h.endDate === h.startDate ? formatDate(h.startDate) : `${formatDate(h.startDate)} – ${formatDate(h.endDate)}` },
        { key: 'a', header: '', className: 'w-24 text-right', cell: (h) => manage && (
          <div className="flex justify-end">
            <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setEditing(h)}><Pencil /></Button>
            <Button size="icon" variant="ghost" aria-label={t('common.delete')} disabled={remove.isPending} onClick={() => remove.mutate(h.id)}><Trash2 /></Button>
          </div>
        ) },
      ]} />
      {editing && <HolidayForm holiday={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} />}
    </section>
  )
}

function HolidayForm({ holiday, onClose }: { holiday?: Holiday; onClose: () => void }) {
  const { t } = useTranslation()
  const [name, setName] = useState(holiday?.name ?? '')
  const [startDate, setStartDate] = useState(holiday?.startDate ?? '')
  const [endDate, setEndDate] = useState(holiday?.endDate ?? '')
  const body = () => ({ name: name.trim(), startDate, endDate: endDate || startDate })
  const save = useEventsMutation(() => (holiday ? eventsApi.updateHoliday(holiday.id, body()) : eventsApi.createHoliday(body())))
  const valid = name.trim() && startDate && (!endDate || endDate >= startDate)
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={holiday ? t('common.edit') : t('events.holidays.new')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="hoName" label={t('events.holidays.name')}><Input id="hoName" value={name} maxLength={150} onChange={(e) => setName(e.target.value)} required /></FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="hoStart" label={t('events.start')}><Input id="hoStart" type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} required /></FormField>
        <FormField id="hoEnd" label={t('events.end')}><Input id="hoEnd" type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} /></FormField>
      </div>
    </FormDialog>
  )
}
