import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { FileDown, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { toast } from '@/core/hooks/useToast'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { todayIso } from '@/core/utils/format'
import { useClasses, useClassrooms } from '@/features/school/hooks/useSchoolQueries'
import { useTeacherLoads } from '@/features/academics/hooks/useAcademicsQueries'
import { saveBlob } from '@/features/students/api/studentsApi'
import { timetableApi } from '../api/timetableApi'
import { useGrid, useTimetableMutation, useVersions } from '../hooks/useTimetableQueries'
import { TimetableGridView } from './TimetableGridView'
import type { GridCell, GridView, TimetableGrid, TimetableVersion } from '../types'

function versionLabel(v: TimetableVersion, t: (key: string) => string) {
  return `${v.name} · ${t(`timetable.status.${v.status}`)}`
}

/** Grids per class, teacher or room; drafts can be edited, published timetables get day-to-day changes. */
export function ViewTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.TIMETABLE_MANAGE)
  const versions = useVersions()
  const [chosenVersion, setVersion] = useState<string>()
  const [view, setView] = useState<GridView>('CLASS')
  const [targetId, setTarget] = useState('')
  const list = (versions.data ?? []).filter((v) => v.status !== 'ARCHIVED' || v.id === chosenVersion)
  const version = list.find((v) => v.id === chosenVersion) ?? list.find((v) => v.status === 'PUBLISHED') ?? list[0]
  const classes = useClasses(version?.academicYearId)
  const teachers = useTeacherLoads(version?.academicYearId)
  const rooms = useClassrooms()
  const grid = useGrid(version?.id, view, targetId || undefined)
  const [selected, setSelected] = useState<GridCell | null>(null)

  const targets = view === 'CLASS' ? (classes.data ?? []).map((c) => ({ id: c.id, name: c.name }))
    : view === 'TEACHER' ? (teachers.data ?? []).map((tl) => ({ id: tl.employeeId, name: tl.fullName }))
      : (rooms.data ?? []).map((r) => ({ id: r.id, name: r.name }))

  if (versions.data && versions.data.length === 0) return <p className="text-muted-foreground">{t('timetable.noVersions')}</p>
  return (
    <div className="grid gap-4">
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4 lg:items-end">
        <div className="grid gap-1">
          <Label htmlFor="ttVersion">{t('timetable.version')}</Label>
          <Select id="ttVersion" value={version?.id ?? ''} onChange={(e) => setVersion(e.target.value)}>
            {list.map((v) => <option key={v.id} value={v.id}>{versionLabel(v, t)}</option>)}
          </Select>
        </div>
        <div className="grid gap-1">
          <Label htmlFor="ttView">{t('timetable.viewBy')}</Label>
          <Select id="ttView" value={view} onChange={(e) => { setView(e.target.value as GridView); setTarget('') }}>
            {(['CLASS', 'TEACHER', 'ROOM'] as GridView[]).map((v) => <option key={v} value={v}>{t(`timetable.views.${v}`)}</option>)}
          </Select>
        </div>
        <div className="grid gap-1">
          <Label htmlFor="ttTarget">{t(`timetable.views.${view}`)}</Label>
          <Select id="ttTarget" value={targetId} onChange={(e) => setTarget(e.target.value)}>
            <option value="">{t('common.choose')}</option>
            {targets.map((x) => <option key={x.id} value={x.id}>{x.name}</option>)}
          </Select>
        </div>
        {grid.data && version && (
          <Button variant="outline" onClick={async () => {
            try {
              saveBlob(await timetableApi.pdf(version.id, view, targetId), `${grid.data.title}.pdf`)
            } catch (error) {
              toast.error(problemMessage(error, t('common.failed')))
            }
          }}><FileDown /> {t('timetable.pdf')}</Button>
        )}
      </div>
      {version && manage && (
        <p className="text-sm text-muted-foreground">
          {version.status === 'DRAFT' ? t('timetable.editHint') : version.status === 'PUBLISHED' ? t('timetable.changeHint') : ''}
        </p>
      )}
      {!targetId ? <p className="text-muted-foreground">{t('timetable.chooseTarget')}</p>
        : grid.data ? (
          <>
            <h3 className="flex items-center gap-2 text-lg font-semibold">
              {grid.data.title} <Badge variant="secondary">{t(`timetable.status.${grid.data.versionStatus}`)}</Badge>
            </h3>
            <TimetableGridView grid={grid.data}
                               onCellClick={manage && version?.status !== 'ARCHIVED' ? setSelected : undefined} />
          </>
        ) : <p className="text-muted-foreground">{grid.isError ? problemMessage(grid.error, t('common.failed')) : t('common.pleaseWait')}</p>}
      {selected && grid.data && version?.status === 'DRAFT' && (
        <MoveDialog cell={selected} grid={grid.data} onClose={() => setSelected(null)} />
      )}
      {selected && grid.data && version?.status === 'PUBLISHED' && (
        <ChangeDialog cell={selected} academicYearId={version.academicYearId} onClose={() => setSelected(null)} />
      )}
    </div>
  )
}

const DAY_KEYS = ['', 'mon', 'tue', 'wed', 'thu', 'fri', 'sat', 'sun']

function MoveDialog({ cell, grid, onClose }: { cell: GridCell; grid: TimetableGrid; onClose: () => void }) {
  const { t } = useTranslation()
  const rooms = useClassrooms()
  const [day, setDay] = useState(cell.dayOfWeek)
  const [periodId, setPeriodId] = useState(cell.periodId)
  const [roomId, setRoomId] = useState(cell.classroomId ?? '')
  const move = useTimetableMutation(() => timetableApi.moveEntry(cell.entryId, { dayOfWeek: day, periodId, classroomId: roomId || undefined }),
    'timetable.moved')
  const remove = useTimetableMutation(() => timetableApi.deleteEntry(cell.entryId), 'common.deleted')
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('timetable.moveTitle')}
                description={`${cell.subjectName} · ${cell.className} · ${cell.teacherName ?? ''}`}
                pending={move.isPending} submitLabel={t('timetable.move')}
                error={move.isError ? problemMessage(move.error, t('common.failed')) : remove.isError ? problemMessage(remove.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); await move.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="mvDay" label={t('timetable.day')}>
          <Select id="mvDay" value={day} onChange={(e) => setDay(Number(e.target.value))}>
            {grid.days.map((d) => <option key={d} value={d}>{t(`timetable.days.${DAY_KEYS[d]}`)}</option>)}
          </Select>
        </FormField>
        <FormField id="mvPeriod" label={t('timetable.period')}>
          <Select id="mvPeriod" value={periodId} onChange={(e) => setPeriodId(e.target.value)}>
            {grid.rows.filter((r) => !r.breakPeriod).map((r) => <option key={r.periodId} value={r.periodId}>{r.name} ({r.startTime.slice(0, 5)})</option>)}
          </Select>
        </FormField>
      </div>
      <FormField id="mvRoom" label={t('timetable.room')}>
        <Select id="mvRoom" value={roomId} onChange={(e) => setRoomId(e.target.value)}>
          <option value="">{t('academics.classSubjects.ownRoom')}</option>
          {rooms.data?.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
        </Select>
      </FormField>
      <Button type="button" variant="ghost" className="justify-self-start text-destructive" disabled={remove.isPending}
              onClick={async () => { await remove.mutateAsync(undefined); onClose() }}>
        <Trash2 /> {t('timetable.removeLesson')}
      </Button>
    </FormDialog>
  )
}

/** The next date (from today) that falls on the lesson's weekday. */
function nextDateFor(dayOfWeek: number) {
  const date = new Date(`${todayIso()}T12:00:00`)
  const current = ((date.getDay() + 6) % 7) + 1
  date.setDate(date.getDate() + ((dayOfWeek - current + 7) % 7))
  return date.toISOString().slice(0, 10)
}

function ChangeDialog({ cell, academicYearId, onClose }: { cell: GridCell; academicYearId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const teachers = useTeacherLoads(academicYearId)
  const [date, setDate] = useState(nextDateFor(cell.dayOfWeek))
  const [reason, setReason] = useState('')
  const [replacement, setReplacement] = useState('')
  const add = useTimetableMutation(() => timetableApi.addChange(cell.entryId,
    { date, reason: reason || undefined, replacementTeacherId: replacement || undefined }), 'timetable.changeSaved')
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('timetable.absenceTitle')}
                description={`${cell.subjectName} · ${cell.className} · ${cell.teacherName ?? ''}`}
                pending={add.isPending} error={add.isError ? problemMessage(add.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); await add.mutateAsync(undefined); onClose() }}>
      <FormField id="chDate" label={t('students.fields.date')} hint={t('timetable.dateHint')}>
        <Input id="chDate" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
      </FormField>
      <FormField id="chTeacher" label={t('timetable.replacement')}>
        <Select id="chTeacher" value={replacement} onChange={(e) => setReplacement(e.target.value)}>
          <option value="">{t('timetable.noCover')}</option>
          {teachers.data?.filter((tl) => tl.status === 'ACTIVE' && tl.employeeId !== cell.teacherId).map((tl) => (
            <option key={tl.employeeId} value={tl.employeeId}>{tl.fullName}</option>
          ))}
        </Select>
      </FormField>
      <FormField id="chReason" label={t('students.fields.reason')}>
        <Textarea id="chReason" value={reason} onChange={(e) => setReason(e.target.value)} />
      </FormField>
    </FormDialog>
  )
}
