import { useMemo, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { Pencil, Plus, Wand2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { Checkbox } from '@/components/ui/checkbox'
import { Label } from '@/components/ui/label'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { useTeacherLoads } from '@/features/academics/hooks/useAcademicsQueries'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { schoolApi } from '../api/schoolApi'
import { schoolKeys, useAcademicYears, useClasses, useEducationLevels, useSchoolMutation, useStreams } from '../hooks/useSchoolQueries'
import { classSchema, editClassSchema, type ClassValues, type EditClassValues } from '../validation/schoolSchemas'
import type { SchoolClass } from '../types'

export function ClassesTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const editable = can(Permissions.ACADEMIC_STRUCTURE_MANAGE)
  const years = useAcademicYears()
  const [selectedYear, setSelectedYear] = useState<string>('')
  const yearId = selectedYear || years.data?.find((y) => y.current)?.id || years.data?.[0]?.id || ''
  const classes = useClasses(yearId || undefined)
  const [dialog, setDialog] = useState<'create' | 'generate' | SchoolClass | null>(null)

  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap items-end gap-2">
        <div className="grid gap-1">
          <Label htmlFor="classYear">{t('school.classes.year')}</Label>
          <Select id="classYear" className="w-40" value={yearId} onChange={(e) => setSelectedYear(e.target.value)}>
            {years.data?.map((year) => (
              <option key={year.id} value={year.id}>{year.name}</option>
            ))}
          </Select>
        </div>
        {editable && yearId && (
          <>
            <Button onClick={() => setDialog('create')}><Plus /> {t('school.classes.add')}</Button>
            <Button variant="outline" onClick={() => setDialog('generate')}><Wand2 /> {t('school.classes.generate')}</Button>
          </>
        )}
      </div>
      <SimpleTable
        rows={classes.data}
        loading={classes.isLoading}
        rowKey={(row) => row.id}
        empty={t('school.classes.empty')}
        columns={[
          { key: 'name', header: t('school.classes.name'), cell: (row) => <span className="font-medium">{row.name}</span> },
          { key: 'grade', header: t('school.classes.grade'), cell: (row) => row.gradeLevelName },
          { key: 'stream', header: t('school.classes.stream'), cell: (row) => row.streamName ?? '—' },
          { key: 'capacity', header: t('school.classes.capacity'), cell: (row) => row.capacity ?? '—' },
          { key: 'teacher', header: t('school.classes.classTeacher'), cell: (row) => row.classTeacherName ?? '—' },
          {
            key: 'status', header: t('school.classes.status'),
            cell: (row) => <Badge variant={row.status === 'ACTIVE' ? 'success' : 'secondary'}>{t(`school.classStatus.${row.status}`)}</Badge>,
          },
          {
            key: 'actions', header: '', className: 'w-14 text-right',
            cell: (row) => editable && (
              <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setDialog(row)}><Pencil /></Button>
            ),
          },
        ]}
      />
      {dialog === 'create' && <CreateClassDialog academicYearId={yearId} onClose={() => setDialog(null)} />}
      {dialog === 'generate' && <GenerateClassesDialog academicYearId={yearId} onClose={() => setDialog(null)} />}
      {dialog && typeof dialog === 'object' && <EditClassDialog schoolClass={dialog} onClose={() => setDialog(null)} />}
    </div>
  )
}

function useGrades() {
  const levels = useEducationLevels()
  return useMemo(() => levels.data?.flatMap((level) => level.gradeLevels) ?? [], [levels.data])
}

function CreateClassDialog({ academicYearId, onClose }: { academicYearId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const grades = useGrades()
  const streams = useStreams()
  const create = useSchoolMutation(schoolApi.createClass, (s) => [schoolKeys.classes(s, academicYearId)])
  const form = useForm<ClassValues>({ resolver: zodResolver(classSchema), defaultValues: { gradeLevelId: '', streamId: '', name: '' } })
  const { errors } = form.formState
  return (
    <FormDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title={t('school.classes.add')}
      pending={create.isPending}
      error={create.isError ? problemMessage(create.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await create.mutateAsync({
          academicYearId,
          gradeLevelId: values.gradeLevelId,
          streamId: values.streamId || undefined,
          name: values.name || undefined,
          capacity: values.capacity,
        })
        onClose()
      })}
    >
      <FormField id="classGrade" label={t('school.classes.grade')} error={errors.gradeLevelId && t(errors.gradeLevelId.message ?? '')}>
        <Select id="classGrade" {...form.register('gradeLevelId')}>
          <option value="">{t('common.choose')}</option>
          {grades.map((grade) => <option key={grade.id} value={grade.id}>{grade.name}</option>)}
        </Select>
      </FormField>
      <FormField id="classStream" label={t('school.classes.stream')}>
        <Select id="classStream" {...form.register('streamId')}>
          <option value="">{t('school.classes.noStream')}</option>
          {streams.data?.map((stream) => <option key={stream.id} value={stream.id}>{stream.name}</option>)}
        </Select>
      </FormField>
      <div className="grid grid-cols-[1fr_7rem] gap-3">
        <FormField id="className" label={t('school.classes.name')} hint={t('school.classes.nameHint')}>
          <Input id="className" {...form.register('name')} />
        </FormField>
        <FormField id="classCapacity" label={t('school.classes.capacity')} error={errors.capacity && t(errors.capacity.message ?? '')}>
          <Input id="classCapacity" type="number" min={1} {...form.register('capacity', { setValueAs: (v) => (v === '' ? undefined : Number(v)) })} />
        </FormField>
      </div>
    </FormDialog>
  )
}

function GenerateClassesDialog({ academicYearId, onClose }: { academicYearId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const grades = useGrades()
  const streams = useStreams()
  const [gradeIds, setGradeIds] = useState<string[]>([])
  const [streamIds, setStreamIds] = useState<string[]>([])
  const generate = useSchoolMutation(schoolApi.generateClasses, (s) => [schoolKeys.classes(s, academicYearId)], 'school.classes.generated')
  const toggle = (list: string[], id: string) => (list.includes(id) ? list.filter((x) => x !== id) : [...list, id])
  return (
    <FormDialog
      open
      wide
      onOpenChange={(open) => !open && onClose()}
      title={t('school.classes.generate')}
      description={t('school.classes.generateHint')}
      submitLabel={t('school.classes.generate')}
      pending={generate.isPending}
      error={generate.isError ? problemMessage(generate.error, t('common.failed')) : null}
      onSubmit={async (event) => {
        event.preventDefault()
        await generate.mutateAsync({ academicYearId, gradeLevelIds: gradeIds, streamIds })
        onClose()
      }}
    >
      <fieldset className="grid gap-2">
        <legend className="mb-1 text-sm font-medium">{t('school.classes.grades')}</legend>
        <div className="grid grid-cols-2 gap-2 sm:grid-cols-3">
          {grades.map((grade) => (
            <label key={grade.id} className="flex items-center gap-2 text-sm">
              <Checkbox checked={gradeIds.includes(grade.id)} onChange={() => setGradeIds(toggle(gradeIds, grade.id))} />
              {grade.name}
            </label>
          ))}
        </div>
      </fieldset>
      <fieldset className="grid gap-2">
        <legend className="mb-1 text-sm font-medium">{t('school.classes.streams')}</legend>
        <div className="flex flex-wrap gap-3">
          {streams.data?.map((stream) => (
            <label key={stream.id} className="flex items-center gap-2 text-sm">
              <Checkbox checked={streamIds.includes(stream.id)} onChange={() => setStreamIds(toggle(streamIds, stream.id))} />
              {stream.name}
            </label>
          ))}
        </div>
      </fieldset>
      <p className="text-xs text-muted-foreground">{t('school.classes.generateAll')}</p>
    </FormDialog>
  )
}

function EditClassDialog({ schoolClass, onClose }: { schoolClass: SchoolClass; onClose: () => void }) {
  const { t } = useTranslation()
  const teachers = useTeacherLoads(schoolClass.academicYearId)
  const [teacherId, setTeacherId] = useState(schoolClass.classTeacherId ?? '')
  const update = useSchoolMutation(
    (values: EditClassValues) => schoolApi.updateClass(schoolClass.id, { ...values, classTeacherId: teacherId || undefined }),
    (s) => [schoolKeys.classes(s, schoolClass.academicYearId)],
  )
  const form = useForm<EditClassValues>({
    resolver: zodResolver(editClassSchema),
    defaultValues: { name: schoolClass.name, capacity: schoolClass.capacity, active: schoolClass.status === 'ACTIVE' },
  })
  const { errors } = form.formState
  return (
    <FormDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title={t('school.classes.edit', { name: schoolClass.name })}
      pending={update.isPending}
      error={update.isError ? problemMessage(update.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await update.mutateAsync(values)
        onClose()
      })}
    >
      <FormField id="editClassName" label={t('school.classes.name')} error={errors.name && t(errors.name.message ?? '')}>
        <Input id="editClassName" {...form.register('name')} />
      </FormField>
      <FormField id="editClassCapacity" label={t('school.classes.capacity')} error={errors.capacity && t(errors.capacity.message ?? '')}>
        <Input id="editClassCapacity" type="number" min={1} {...form.register('capacity', { setValueAs: (v) => (v === '' ? undefined : Number(v)) })} />
      </FormField>
      <label className="flex items-center gap-2 text-sm">
        <Checkbox {...form.register('active')} /> {t('school.classes.activeLabel')}
      </label>
      <FormField id="editClassTeacher" label={t('school.classes.classTeacher')} hint={t('school.classes.classTeacherHint')}>
        <Select id="editClassTeacher" value={teacherId} onChange={(e) => setTeacherId(e.target.value)}>
          <option value="">—</option>
          {teachers.data?.filter((tl) => tl.status === 'ACTIVE' || tl.employeeId === teacherId).map((tl) => (
            <option key={tl.employeeId} value={tl.employeeId}>{tl.fullName}</option>
          ))}
        </Select>
      </FormField>
    </FormDialog>
  )
}
