import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Plus, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select } from '@/components/ui/select'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate } from '@/core/utils/format'
import { YearSelect } from '@/features/students/components/ClassSelect'
import { useDefaultYearId } from '@/features/students/hooks/useDefaultYearId'
import { academicsApi } from '../api/academicsApi'
import { useAcademicsMutation, useActivityCalendars } from '../hooks/useAcademicsQueries'
import { ACTIVITY_TYPES, type ActivityCalendar, type ActivityType } from '../types'

export function ActivityCalendarTab() {
  const { t, i18n } = useTranslation()
  const locale = i18n.language === 'en' ? 'en-TZ' : 'sw-TZ'
  const { can } = usePermissions()
  const manage = can(Permissions.ACADEMICS_MANAGE)
  const defaultYear = useDefaultYearId()
  const [chosen, setChosen] = useState<string>()
  const yearId = chosen ?? defaultYear
  const calendars = useActivityCalendars(yearId)
  const [adding, setAdding] = useState<ActivityCalendar | 'calendar' | null>(null)
  const publish = useAcademicsMutation((c: ActivityCalendar) => academicsApi.publishCalendar(c.id, c.status === 'DRAFT'))
  const removeItem = useAcademicsMutation((v: { id: string; itemId: string }) => academicsApi.removeCalendarItem(v.id, v.itemId), 'common.deleted')
  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap items-end gap-3">
        <div className="grid w-48 gap-1">
          <Label htmlFor="acYear">{t('students.fields.academicYear')}</Label>
          <YearSelect id="acYear" value={yearId} onChange={setChosen} />
        </div>
        {manage && yearId && <Button onClick={() => setAdding('calendar')}><Plus /> {t('academics.calendar.add')}</Button>}
      </div>
      {calendars.data?.length === 0 && <p className="text-muted-foreground">{t('academics.calendar.empty')}</p>}
      {calendars.data?.map((c) => (
        <Card key={c.id}>
          <CardHeader className="flex-row flex-wrap items-center justify-between gap-2">
            <CardTitle className="flex items-center gap-2">
              {c.name}
              <Badge variant={c.status === 'PUBLISHED' ? 'success' : 'secondary'}>{t(`academics.calendar.status.${c.status}`)}</Badge>
            </CardTitle>
            {manage && (
              <div className="flex gap-2">
                <Button size="sm" variant="outline" onClick={() => setAdding(c)}><Plus /> {t('academics.calendar.addItem')}</Button>
                <Button size="sm" variant="outline" disabled={publish.isPending} onClick={() => publish.mutate(c)}>
                  {c.status === 'DRAFT' ? t('academics.calendar.publish') : t('academics.calendar.unpublish')}
                </Button>
              </div>
            )}
          </CardHeader>
          <CardContent className="grid gap-2">
            {c.items.length === 0 && <p className="text-sm text-muted-foreground">{t('academics.calendar.noItems')}</p>}
            {c.items.map((item) => (
              <div key={item.id} className="flex flex-wrap items-center gap-3 rounded-md border px-3 py-2 text-sm">
                <span className="min-w-40 text-muted-foreground">
                  {formatDate(item.startDate, locale)}{item.endDate && item.endDate !== item.startDate ? ` – ${formatDate(item.endDate, locale)}` : ''}
                </span>
                <span className="flex-1 font-medium">{item.title}</span>
                <Badge variant="outline">{t(`academics.activity.${item.activityType}`)}</Badge>
                {manage && (
                  <Button size="icon" variant="ghost" aria-label={t('common.delete')}
                          onClick={() => removeItem.mutate({ id: c.id, itemId: item.id })}><Trash2 /></Button>
                )}
              </div>
            ))}
          </CardContent>
        </Card>
      ))}
      {adding === 'calendar' && yearId && <NewCalendarDialog yearId={yearId} onClose={() => setAdding(null)} />}
      {adding && adding !== 'calendar' && <ItemDialog calendar={adding} onClose={() => setAdding(null)} />}
    </div>
  )
}

function NewCalendarDialog({ yearId, onClose }: { yearId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const [name, setName] = useState('')
  const create = useAcademicsMutation(() => academicsApi.createCalendar(yearId, name.trim()))
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('academics.calendar.add')}
                pending={create.isPending} error={create.isError ? problemMessage(create.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!name.trim()) return; await create.mutateAsync(undefined); onClose() }}>
      <FormField id="acName" label={t('students.fields.name')}><Input id="acName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
    </FormDialog>
  )
}

function ItemDialog({ calendar, onClose }: { calendar: ActivityCalendar; onClose: () => void }) {
  const { t } = useTranslation()
  const [title, setTitle] = useState('')
  const [startDate, setStart] = useState('')
  const [endDate, setEnd] = useState('')
  const [activityType, setType] = useState<ActivityType>('EXAMS')
  const add = useAcademicsMutation(() => academicsApi.addCalendarItem(calendar.id,
    { title: title.trim(), startDate, endDate: endDate || undefined, activityType }))
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('academics.calendar.addItem')}
                pending={add.isPending} error={add.isError ? problemMessage(add.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!title.trim() || !startDate) return; await add.mutateAsync(undefined); onClose() }}>
      <FormField id="aiTitle" label={t('academics.calendar.itemTitle')}><Input id="aiTitle" value={title} onChange={(e) => setTitle(e.target.value)} /></FormField>
      <FormField id="aiType" label={t('academics.calendar.type')}>
        <Select id="aiType" value={activityType} onChange={(e) => setType(e.target.value as ActivityType)}>
          {ACTIVITY_TYPES.map((a) => <option key={a} value={a}>{t(`academics.activity.${a}`)}</option>)}
        </Select>
      </FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="aiStart" label={t('academics.calendar.start')}><Input id="aiStart" type="date" value={startDate} onChange={(e) => setStart(e.target.value)} /></FormField>
        <FormField id="aiEnd" label={t('academics.calendar.end')}><Input id="aiEnd" type="date" value={endDate} onChange={(e) => setEnd(e.target.value)} /></FormField>
      </div>
    </FormDialog>
  )
}
