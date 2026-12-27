import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Pencil, Plus, Trash2, Wand2 } from 'lucide-react'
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
import { ClassSelect, YearSelect } from '@/features/students/components/ClassSelect'
import { useDefaultYearId } from '@/features/students/hooks/useDefaultYearId'
import { academicsApi } from '../api/academicsApi'
import { useAcademicsMutation, useClassSubjects, useSubjects, useTeacherLoads } from '../hooks/useAcademicsQueries'
import { ROOM_TYPES, type ClassSubject } from '../types'

/** Subjects per class with weekly load and teacher: the input of the timetable. */
export function ClassSubjectsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.ACADEMICS_MANAGE)
  const defaultYear = useDefaultYearId()
  const [chosenYear, setYear] = useState<string>()
  const [classId, setClassId] = useState('')
  const yearId = chosenYear ?? defaultYear
  const classSubjects = useClassSubjects(yearId, classId || undefined)
  const teachers = useTeacherLoads(yearId)
  const [dialog, setDialog] = useState<ClassSubject | 'add' | null>(null)
  const generate = useAcademicsMutation(() => academicsApi.generateClassSubjects(yearId!, classId ? [classId] : undefined),
    'academics.classSubjects.generated')
  const assign = useAcademicsMutation((v: { classSubjectId: string; employeeId: string }) => academicsApi.assignTeacher(v))
  const remove = useAcademicsMutation((id: string) => academicsApi.deleteClassSubject(id), 'common.deleted')
  const total = (classSubjects.data ?? []).filter((cs) => cs.active).reduce((sum, cs) => sum + cs.periodsPerWeek, 0)

  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap items-end gap-3">
        <div className="grid gap-1">
          <Label htmlFor="csYear">{t('students.fields.academicYear')}</Label>
          <YearSelect id="csYear" value={yearId} onChange={(v) => { setYear(v); setClassId('') }} />
        </div>
        <div className="grid gap-1">
          <Label htmlFor="csClass">{t('students.fields.class')}</Label>
          <ClassSelect id="csClass" yearId={yearId} value={classId} onChange={setClassId} placeholder={t('students.allClasses')} />
        </div>
        {manage && yearId && (
          <div className="flex flex-wrap gap-2">
            <Button variant="outline" disabled={generate.isPending} onClick={() => generate.mutate(undefined)}>
              <Wand2 /> {classId ? t('academics.classSubjects.generateOne') : t('academics.classSubjects.generateAll')}
            </Button>
            {classId && <Button onClick={() => setDialog('add')}><Plus /> {t('academics.classSubjects.add')}</Button>}
          </div>
        )}
        {classId && <p className="pb-2 text-sm text-muted-foreground">{t('academics.classSubjects.total', { count: total })}</p>}
      </div>
      <SimpleTable
        rows={classSubjects.data} loading={classSubjects.isLoading} rowKey={(cs) => cs.id} empty={t('academics.classSubjects.empty')}
        columns={[
          ...(classId ? [] : [{ key: 'class', header: t('students.fields.class'), cell: (cs: ClassSubject) => cs.className }]),
          {
            key: 'subject', header: t('academics.subject'),
            cell: (cs) => (
              <span className={cs.active ? '' : 'text-muted-foreground line-through'}>
                <span className="font-medium">{cs.subjectName}</span> <span className="text-xs text-muted-foreground">{cs.subjectCode}</span>
                {!cs.compulsory && <Badge variant="outline" className="ml-2">{t('academics.elective', { count: cs.electiveStudents })}</Badge>}
              </span>
            ),
          },
          {
            key: 'load', header: t('academics.classSubjects.load'),
            cell: (cs) => (
              <span className="text-sm">
                {t('academics.classSubjects.periods', { count: cs.periodsPerWeek })}
                {cs.doublePeriods > 0 && ` · ${t('academics.classSubjects.doubles', { count: cs.doublePeriods })}`}
                {cs.requiresRoomType && <Badge variant="secondary" className="ml-2">{t(`school.roomTypes.${cs.requiresRoomType}`)}</Badge>}
              </span>
            ),
          },
          {
            key: 'teacher', header: t('academics.teacher'),
            cell: (cs) => manage ? (
              <Select aria-label={t('academics.teacher')} className="h-9 min-w-44" value={cs.teacherId ?? ''}
                      onChange={(e) => e.target.value && assign.mutate({ classSubjectId: cs.id, employeeId: e.target.value })}>
                <option value="">{t('academics.noTeacher')}</option>
                {teachers.data?.filter((tl) => tl.status === 'ACTIVE').map((tl) => (
                  <option key={tl.employeeId} value={tl.employeeId}>
                    {tl.fullName} ({tl.assignedPeriods}{tl.maxPeriodsPerWeek ? `/${tl.maxPeriodsPerWeek}` : ''})
                  </option>
                ))}
              </Select>
            ) : (cs.teacherName ?? <span className="text-muted-foreground">{t('academics.noTeacher')}</span>),
          },
          {
            key: 'actions', header: '', className: 'w-24 text-right',
            cell: (cs) => manage && (
              <div className="flex justify-end gap-1">
                <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setDialog(cs)}><Pencil /></Button>
                <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => remove.mutate(cs.id)}><Trash2 /></Button>
              </div>
            ),
          },
        ]}
      />
      {dialog && <ClassSubjectDialog classSubject={dialog === 'add' ? undefined : dialog} classId={classId} onClose={() => setDialog(null)} />}
    </div>
  )
}

function ClassSubjectDialog({ classSubject, classId, onClose }: { classSubject?: ClassSubject; classId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const subjects = useSubjects()
  const [subjectId, setSubjectId] = useState('')
  const [periods, setPeriods] = useState(String(classSubject?.periodsPerWeek ?? 4))
  const [doubles, setDoubles] = useState(String(classSubject?.doublePeriods ?? 0))
  const [roomType, setRoomType] = useState(classSubject?.requiresRoomType ?? '')
  const [active, setActive] = useState(classSubject?.active ?? true)
  const save = useAcademicsMutation(() => {
    const body = { periodsPerWeek: Number(periods), doublePeriods: Number(doubles), requiresRoomType: roomType || undefined, active }
    return classSubject ? academicsApi.updateClassSubject(classSubject.id, body)
      : academicsApi.createClassSubject({ ...body, classId, subjectId })
  })
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()}
                title={classSubject ? `${classSubject.subjectName} · ${classSubject.className}` : t('academics.classSubjects.add')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => {
                  e.preventDefault()
                  if (!classSubject && !subjectId) return
                  await save.mutateAsync(undefined)
                  onClose()
                }}>
      {!classSubject && (
        <FormField id="csSubject" label={t('academics.subject')}>
          <Select id="csSubject" value={subjectId} onChange={(e) => setSubjectId(e.target.value)}>
            <option value="">{t('common.choose')}</option>
            {subjects.data?.filter((s) => s.active).map((s) => <option key={s.id} value={s.id}>{s.name} ({s.code})</option>)}
          </Select>
        </FormField>
      )}
      <div className="grid gap-3 sm:grid-cols-3">
        <FormField id="csPeriods" label={t('academics.classSubjects.periodsPerWeek')}>
          <Input id="csPeriods" type="number" min={1} max={20} value={periods} onChange={(e) => setPeriods(e.target.value)} />
        </FormField>
        <FormField id="csDoubles" label={t('academics.classSubjects.doublePeriods')} hint={t('academics.classSubjects.doubleHint')}>
          <Input id="csDoubles" type="number" min={0} max={10} value={doubles} onChange={(e) => setDoubles(e.target.value)} />
        </FormField>
        <FormField id="csRoom" label={t('academics.classSubjects.roomType')}>
          <Select id="csRoom" value={roomType} onChange={(e) => setRoomType(e.target.value)}>
            <option value="">{t('academics.classSubjects.ownRoom')}</option>
            {ROOM_TYPES.map((r) => <option key={r} value={r}>{t(`school.roomTypes.${r}`)}</option>)}
          </Select>
        </FormField>
      </div>
      {classSubject && (
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" className="size-4 accent-primary" checked={active} onChange={(e) => setActive(e.target.checked)} />
          {t('academics.active')}
        </label>
      )}
    </FormDialog>
  )
}
