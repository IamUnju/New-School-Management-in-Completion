import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { Pencil, Plus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { schoolApi } from '../api/schoolApi'
import { schoolKeys, useEducationLevels, useSchoolMutation } from '../hooks/useSchoolQueries'
import { gradeSchema, type GradeValues } from '../validation/schoolSchemas'
import type { EducationLevel, GradeLevel } from '../types'

export function GradeLevelsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const editable = can(Permissions.ACADEMIC_STRUCTURE_MANAGE)
  const levels = useEducationLevels()
  const [editing, setEditing] = useState<{ level: EducationLevel; grade?: GradeLevel } | null>(null)

  if (levels.isLoading) return <Skeleton className="h-64 w-full" />

  return (
    <div className="grid gap-4 md:grid-cols-2">
      {levels.data?.map((level) => (
        <Card key={level.id}>
          <CardHeader className="flex-row items-start justify-between gap-2">
            <div className="grid gap-1">
              <CardTitle>{level.name}</CardTitle>
              <CardDescription>{t('school.levels.gradeCount', { count: level.gradeLevels.length })}</CardDescription>
            </div>
            {editable && (
              <Button size="sm" variant="outline" onClick={() => setEditing({ level })}>
                <Plus /> {t('school.levels.addGrade')}
              </Button>
            )}
          </CardHeader>
          <CardContent className="grid gap-1">
            {level.gradeLevels.map((grade) => (
              <div key={grade.id} className="flex items-center justify-between rounded-md px-2 py-1.5 hover:bg-muted/50">
                <span>{grade.name}</span>
                <span className="flex items-center gap-2 text-xs text-muted-foreground">
                  <span className="font-mono">{grade.code}</span>
                  <span>#{grade.sequenceNumber}</span>
                  {editable && (
                    <Button size="icon" variant="ghost" className="size-7" aria-label={t('common.edit')}
                            onClick={() => setEditing({ level, grade })}>
                      <Pencil />
                    </Button>
                  )}
                </span>
              </div>
            ))}
          </CardContent>
        </Card>
      ))}
      <p className="text-sm text-muted-foreground md:col-span-2">{t('school.levels.hint')}</p>
      {editing && <GradeDialog level={editing.level} grade={editing.grade} onClose={() => setEditing(null)} />}
    </div>
  )
}

function GradeDialog({ level, grade, onClose }: { level: EducationLevel; grade?: GradeLevel; onClose: () => void }) {
  const { t } = useTranslation()
  const save = useSchoolMutation(
    (values: GradeValues) => (grade ? schoolApi.updateGrade(grade.id, values) : schoolApi.addGrade(level.id, values)),
    (s) => [schoolKeys.levels(s)],
  )
  const form = useForm<GradeValues>({
    resolver: zodResolver(gradeSchema),
    defaultValues: grade ?? { name: '', code: '', sequenceNumber: 0 },
  })
  const { errors } = form.formState
  return (
    <FormDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title={grade ? t('school.levels.editGrade') : t('school.levels.addGradeTo', { level: level.name })}
      pending={save.isPending}
      error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await save.mutateAsync(values)
        onClose()
      })}
    >
      <FormField id="gradeName" label={t('school.levels.gradeName')} error={errors.name && t(errors.name.message ?? '')}>
        <Input id="gradeName" {...form.register('name')} />
      </FormField>
      <div className="grid grid-cols-2 gap-3">
        <FormField id="gradeCode" label={t('school.levels.gradeCode')} hint={t('school.levels.gradeCodeHint')}
                   error={errors.code && t(errors.code.message ?? '')}>
          <Input id="gradeCode" className="uppercase" {...form.register('code')} />
        </FormField>
        <FormField id="gradeSequence" label={t('school.levels.sequence')} error={errors.sequenceNumber && t(errors.sequenceNumber.message ?? '')}>
          <Input id="gradeSequence" type="number" min={1} {...form.register('sequenceNumber', { valueAsNumber: true })} />
        </FormField>
      </div>
    </FormDialog>
  )
}
