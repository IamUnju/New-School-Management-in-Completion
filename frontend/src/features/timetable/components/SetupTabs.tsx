import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Pencil, Plus, Save, Trash2, Wand2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { cn } from '@/core/utils/cn'
import { formatDate, todayIso } from '@/core/utils/format'
import { useClassrooms, useEducationLevels } from '@/features/school/hooks/useSchoolQueries'
import { timetableApi } from '../api/timetableApi'
import { useChanges, usePeriods, useRoomAvailability, useTimetableMutation } from '../hooks/useTimetableQueries'
import type { Period } from '../types'

const DAYS = [1, 2, 3, 4, 5]
const DAY_KEYS = ['', 'mon', 'tue', 'wed', 'thu', 'fri', 'sat', 'sun']

/** The school day: periods and breaks, school-wide or for one education level. */
export function PeriodsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.TIMETABLE_MANAGE)
  const periods = usePeriods()
  const levels = useEducationLevels()
  const [dialog, setDialog] = useState<Period | 'add' | null>(null)
  const defaults = useTimetableMutation(() => timetableApi.defaultPeriods(), 'timetable.periodsCreated')
  const remove = useTimetableMutation((id: string) => timetableApi.deletePeriod(id), 'common.deleted')
  const planName = (levelId?: string) => levelId ? levels.data?.find((l) => l.id === levelId)?.name ?? '—' : t('timetable.schoolWide')
  return (
    <div className="grid gap-4">
      {manage && (
        <div className="flex flex-wrap gap-2">
          <Button onClick={() => setDialog('add')}><Plus /> {t('timetable.addPeriod')}</Button>
          {periods.data?.length === 0 && (
            <Button variant="outline" disabled={defaults.isPending} onClick={() => defaults.mutate(undefined)}><Wand2 /> {t('timetable.defaultDay')}</Button>
          )}
        </div>
      )}
      <SimpleTable
        rows={periods.data} loading={periods.isLoading} rowKey={(p) => p.id} empty={t('timetable.noPeriods')}
        columns={[
          { key: 'plan', header: t('timetable.dayPlan'), cell: (p) => planName(p.levelId) },
          { key: 'seq', header: '#', cell: (p) => p.sequenceNumber },
          { key: 'name', header: t('students.fields.name'), cell: (p) => <span className="font-medium">{p.name}</span> },
          { key: 'time', header: t('timetable.time'), cell: (p) => `${p.startTime.slice(0, 5)}–${p.endTime.slice(0, 5)}` },
          { key: 'break', header: '', cell: (p) => p.breakPeriod && <Badge variant="secondary">{t('timetable.break')}</Badge> },
          {
            key: 'a', header: '', className: 'w-24 text-right',
            cell: (p) => manage && (
              <div className="flex justify-end gap-1">
                <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setDialog(p)}><Pencil /></Button>
                <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => remove.mutate(p.id)}><Trash2 /></Button>
              </div>
            ),
          },
        ]}
      />
      {dialog && <PeriodDialog period={dialog === 'add' ? undefined : dialog} next={(periods.data?.length ?? 0) + 1} onClose={() => setDialog(null)} />}
    </div>
  )
}

function PeriodDialog({ period, next, onClose }: { period?: Period; next: number; onClose: () => void }) {
  const { t } = useTranslation()
  const levels = useEducationLevels()
  const [levelId, setLevelId] = useState(period?.levelId ?? '')
  const [name, setName] = useState(period?.name ?? '')
  const [sequence, setSequence] = useState(String(period?.sequenceNumber ?? next))
  const [start, setStart] = useState(period?.startTime.slice(0, 5) ?? '07:30')
  const [end, setEnd] = useState(period?.endTime.slice(0, 5) ?? '08:10')
  const [isBreak, setBreak] = useState(period?.breakPeriod ?? false)
  const save = useTimetableMutation(() => {
    const body = { levelId: levelId || undefined, name: name.trim(), sequenceNumber: Number(sequence), startTime: start, endTime: end, breakPeriod: isBreak }
    return period ? timetableApi.updatePeriod(period.id, body) : timetableApi.createPeriod(body)
  })
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={period ? t('timetable.editPeriod') : t('timetable.addPeriod')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!name.trim()) return; await save.mutateAsync(undefined); onClose() }}>
      {!period && (
        <FormField id="pdPlan" label={t('timetable.dayPlan')} hint={t('timetable.dayPlanHint')}>
          <Select id="pdPlan" value={levelId} onChange={(e) => setLevelId(e.target.value)}>
            <option value="">{t('timetable.schoolWide')}</option>
            {levels.data?.map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}
          </Select>
        </FormField>
      )}
      <div className="grid gap-3 sm:grid-cols-[5rem_1fr]">
        <FormField id="pdSeq" label="#"><Input id="pdSeq" type="number" min={1} max={30} value={sequence} onChange={(e) => setSequence(e.target.value)} /></FormField>
        <FormField id="pdName" label={t('students.fields.name')}><Input id="pdName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
      </div>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="pdStart" label={t('timetable.starts')}><Input id="pdStart" type="time" value={start} onChange={(e) => setStart(e.target.value)} /></FormField>
        <FormField id="pdEnd" label={t('timetable.ends')}><Input id="pdEnd" type="time" value={end} onChange={(e) => setEnd(e.target.value)} /></FormField>
      </div>
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" className="size-4 accent-primary" checked={isBreak} onChange={(e) => setBreak(e.target.checked)} /> {t('timetable.break')}
      </label>
    </FormDialog>
  )
}

/** Tap the times a room cannot be used; the generator and manual edits respect them. */
export function RoomsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.TIMETABLE_MANAGE)
  const rooms = useClassrooms()
  const periods = usePeriods()
  const [roomId, setRoomId] = useState('')
  const availability = useRoomAvailability(roomId || undefined)
  const [edits, setEdits] = useState<Record<string, Set<string>>>({})
  const saved = useMemo(() => new Set((availability.data?.unavailable ?? []).map((s) => `${s.dayOfWeek}:${s.periodId}`)), [availability.data])
  const blocked = edits[roomId] ?? saved
  const save = useTimetableMutation(() => timetableApi.setRoomAvailability(roomId, [...blocked].map((key) => {
    const [day, periodId] = key.split(':')
    return { dayOfWeek: Number(day), periodId }
  })))
  const toggle = (key: string) => {
    const next = new Set(blocked)
    if (next.has(key)) next.delete(key)
    else next.add(key)
    setEdits((current) => ({ ...current, [roomId]: next }))
  }
  const teaching = (periods.data ?? []).filter((p) => !p.breakPeriod && !p.levelId)
  return (
    <div className="grid gap-4">
      <div className="grid w-64 gap-1">
        <Label htmlFor="raRoom">{t('timetable.room')}</Label>
        <Select id="raRoom" value={roomId} onChange={(e) => setRoomId(e.target.value)}>
          <option value="">{t('common.choose')}</option>
          {rooms.data?.map((r) => <option key={r.id} value={r.id}>{r.name} ({t(`school.roomTypes.${r.roomType}`)})</option>)}
        </Select>
      </div>
      {roomId && (
        <>
          <p className="text-sm text-muted-foreground">{t('timetable.roomHint')}</p>
          <div className="min-w-0 overflow-x-auto rounded-xl border bg-card">
            <table className="w-full min-w-[560px] text-sm">
              <thead className="bg-muted/40">
                <tr>
                  <th className="px-2 py-2 text-left font-medium">{t('timetable.period')}</th>
                  {DAYS.map((d) => <th key={d} className="px-2 py-2 text-left font-medium">{t(`timetable.days.${DAY_KEYS[d]}`)}</th>)}
                </tr>
              </thead>
              <tbody>
                {teaching.map((p) => (
                  <tr key={p.id} className="border-t">
                    <td className="px-2 py-1">{p.name} <span className="text-xs text-muted-foreground">{p.startTime.slice(0, 5)}</span></td>
                    {DAYS.map((d) => {
                      const key = `${d}:${p.id}`
                      const off = blocked.has(key)
                      return (
                        <td key={d} className="px-1 py-1">
                          <button type="button" disabled={!manage} aria-pressed={off} onClick={() => toggle(key)}
                                  className={cn('h-9 w-full rounded-md border text-xs', off ? 'border-destructive bg-destructive/15 text-destructive' : 'hover:bg-muted')}>
                            {off ? t('timetable.unavailable') : t('timetable.available')}
                          </button>
                        </td>
                      )
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {manage && <Button className="justify-self-end" disabled={save.isPending} onClick={() => save.mutate(undefined)}><Save /> {t('common.save')}</Button>}
        </>
      )}
    </div>
  )
}

/** Day-to-day changes (absent teachers and their cover) for a date. */
export function ChangesTab() {
  const { t, i18n } = useTranslation()
  const locale = i18n.language === 'en' ? 'en-TZ' : 'sw-TZ'
  const { can } = usePermissions()
  const [date, setDate] = useState(todayIso())
  const changes = useChanges(date)
  const remove = useTimetableMutation((id: string) => timetableApi.deleteChange(id), 'common.deleted')
  return (
    <div className="grid gap-4">
      <div className="grid w-48 gap-1">
        <Label htmlFor="chgDate">{t('students.fields.date')}</Label>
        <Input id="chgDate" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
      </div>
      <p className="text-sm text-muted-foreground">{t('timetable.changesFor', { date: formatDate(date, locale) })}</p>
      <SimpleTable
        rows={changes.data} loading={changes.isLoading} rowKey={(c) => c.id} empty={t('timetable.noChanges')}
        columns={[
          { key: 'time', header: t('timetable.period'), cell: (c) => `${c.periodName} · ${c.startTime.slice(0, 5)}` },
          { key: 'lesson', header: t('timetable.lesson'), cell: (c) => `${c.subjectName ?? ''} · ${c.className ?? ''}` },
          { key: 'absent', header: t('timetable.absentTeacher'), cell: (c) => c.teacherName },
          {
            key: 'cover', header: t('timetable.replacement'),
            cell: (c) => c.replacementTeacherName ?? <Badge variant="destructive">{t('timetable.noCover')}</Badge>,
          },
          { key: 'reason', header: t('students.fields.reason'), cell: (c) => c.reason ?? '—' },
          {
            key: 'a', header: '', className: 'w-14 text-right',
            cell: (c) => can(Permissions.TIMETABLE_MANAGE) && (
              <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => remove.mutate(c.id)}><Trash2 /></Button>
            ),
          },
        ]}
      />
    </div>
  )
}
