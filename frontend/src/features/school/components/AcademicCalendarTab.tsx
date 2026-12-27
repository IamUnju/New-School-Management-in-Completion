import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { CalendarPlus, Plus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { formatDate } from '@/core/utils/format'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { schoolApi } from '../api/schoolApi'
import { schoolKeys, useAcademicYears, useSchoolMutation } from '../hooks/useSchoolQueries'
import { academicYearSchema, termSchema, type AcademicYearValues, type TermValues } from '../validation/schoolSchemas'
import type { AcademicYear, CalendarStatus } from '../types'

const statusVariant: Record<CalendarStatus, 'secondary' | 'success' | 'outline'> = {
  PLANNED: 'outline',
  ACTIVE: 'success',
  CLOSED: 'secondary',
}

export function AcademicCalendarTab() {
  const { t, i18n } = useTranslation()
  const locale = i18n.language === 'en' ? 'en-TZ' : 'sw-TZ'
  const { can } = usePermissions()
  const editable = can(Permissions.ACADEMIC_STRUCTURE_MANAGE)
  const years = useAcademicYears()
  const invalidate = (s: string) => [schoolKeys.years(s), schoolKeys.classes(s)]
  const activateYear = useSchoolMutation(schoolApi.activateYear, invalidate)
  const closeYear = useSchoolMutation(schoolApi.closeYear, invalidate)
  const activateTerm = useSchoolMutation(schoolApi.activateTerm, invalidate)
  const closeTerm = useSchoolMutation(schoolApi.closeTerm, invalidate)
  const [yearDialog, setYearDialog] = useState(false)
  const [termDialogFor, setTermDialogFor] = useState<AcademicYear | null>(null)

  if (years.isLoading) return <Skeleton className="h-64 w-full" />

  return (
    <div className="grid gap-4">
      {editable && (
        <div>
          <Button onClick={() => setYearDialog(true)}>
            <CalendarPlus /> {t('school.calendar.newYear')}
          </Button>
        </div>
      )}
      {years.data?.length === 0 && <p className="text-muted-foreground">{t('school.calendar.empty')}</p>}
      {years.data?.map((year) => (
        <Card key={year.id}>
          <CardHeader className="flex-row flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <CardTitle>{year.name}</CardTitle>
              <Badge variant={statusVariant[year.status]}>{t(`school.status.${year.status}`)}</Badge>
              {year.current && <Badge>{t('school.calendar.current')}</Badge>}
            </div>
            <div className="flex flex-wrap gap-2">
              <span className="text-sm text-muted-foreground">
                {formatDate(year.startDate, locale)} – {formatDate(year.endDate, locale)}
              </span>
              {editable && year.status !== 'CLOSED' && (
                <>
                  {!year.current && (
                    <Button size="sm" variant="outline" onClick={() => activateYear.mutate(year.id)}>
                      {t('school.calendar.makeCurrent')}
                    </Button>
                  )}
                  {year.status === 'ACTIVE' && (
                    <Button size="sm" variant="outline" onClick={() => closeYear.mutate(year.id)}>
                      {t('school.calendar.closeYear')}
                    </Button>
                  )}
                  <Button size="sm" variant="secondary" onClick={() => setTermDialogFor(year)}>
                    <Plus /> {t('school.calendar.addTerm')}
                  </Button>
                </>
              )}
            </div>
          </CardHeader>
          <CardContent className="grid gap-2">
            {year.terms.length === 0 && <p className="text-sm text-muted-foreground">{t('school.calendar.noTerms')}</p>}
            {year.terms.map((term) => (
              <div key={term.id} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border px-3 py-2">
                <div className="flex items-center gap-2">
                  <span className="font-medium">{term.name}</span>
                  <Badge variant={statusVariant[term.status]}>{t(`school.status.${term.status}`)}</Badge>
                </div>
                <div className="flex items-center gap-2 text-sm text-muted-foreground">
                  {formatDate(term.startDate, locale)} – {formatDate(term.endDate, locale)}
                  {editable && year.status === 'ACTIVE' && term.status === 'PLANNED' && (
                    <Button size="sm" variant="outline" onClick={() => activateTerm.mutate(term.id)}>
                      {t('school.calendar.startTerm')}
                    </Button>
                  )}
                  {editable && term.status === 'ACTIVE' && (
                    <Button size="sm" variant="outline" onClick={() => closeTerm.mutate(term.id)}>
                      {t('school.calendar.endTerm')}
                    </Button>
                  )}
                </div>
              </div>
            ))}
          </CardContent>
        </Card>
      ))}
      <YearDialog open={yearDialog} onOpenChange={setYearDialog} />
      {termDialogFor && <TermDialog year={termDialogFor} onClose={() => setTermDialogFor(null)} />}
    </div>
  )
}

function YearDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (open: boolean) => void }) {
  const { t } = useTranslation()
  const create = useSchoolMutation(schoolApi.createYear, (s) => [schoolKeys.years(s)])
  const form = useForm<AcademicYearValues>({ resolver: zodResolver(academicYearSchema) })
  const { errors } = form.formState
  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={t('school.calendar.newYear')}
      pending={create.isPending}
      error={create.isError ? problemMessage(create.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await create.mutateAsync(values)
        form.reset()
        onOpenChange(false)
      })}
    >
      <FormField id="yearName" label={t('school.calendar.yearName')} error={errors.name && t(errors.name.message ?? '')}>
        <Input id="yearName" placeholder="2028" {...form.register('name')} />
      </FormField>
      <div className="grid grid-cols-2 gap-3">
        <FormField id="startDate" label={t('school.calendar.startDate')} error={errors.startDate && t(errors.startDate.message ?? '')}>
          <Input id="startDate" type="date" {...form.register('startDate')} />
        </FormField>
        <FormField id="endDate" label={t('school.calendar.endDate')} error={errors.endDate && t(errors.endDate.message ?? '')}>
          <Input id="endDate" type="date" {...form.register('endDate')} />
        </FormField>
      </div>
    </FormDialog>
  )
}

function TermDialog({ year, onClose }: { year: AcademicYear; onClose: () => void }) {
  const { t } = useTranslation()
  const add = useSchoolMutation((values: TermValues) => schoolApi.addTerm(year.id, values), (s) => [schoolKeys.years(s)])
  const nextNumber = Math.max(0, ...year.terms.map((term) => term.termNumber)) + 1
  const form = useForm<TermValues>({
    resolver: zodResolver(termSchema),
    defaultValues: { name: `Term ${nextNumber}`, termNumber: nextNumber, startDate: '', endDate: '' },
  })
  const { errors } = form.formState
  return (
    <FormDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title={t('school.calendar.addTermTo', { year: year.name })}
      pending={add.isPending}
      error={add.isError ? problemMessage(add.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await add.mutateAsync(values)
        onClose()
      })}
    >
      <div className="grid grid-cols-[1fr_6rem] gap-3">
        <FormField id="termName" label={t('school.calendar.termName')}>
          <Input id="termName" {...form.register('name')} />
        </FormField>
        <FormField id="termNumber" label={t('school.calendar.termNumber')} error={errors.termNumber && t(errors.termNumber.message ?? '')}>
          <Input id="termNumber" type="number" min={1} max={6} {...form.register('termNumber', { valueAsNumber: true })} />
        </FormField>
      </div>
      <div className="grid grid-cols-2 gap-3">
        <FormField id="termStart" label={t('school.calendar.startDate')} error={errors.startDate && t(errors.startDate.message ?? '')}>
          <Input id="termStart" type="date" min={year.startDate} max={year.endDate} {...form.register('startDate')} />
        </FormField>
        <FormField id="termEnd" label={t('school.calendar.endDate')} error={errors.endDate && t(errors.endDate.message ?? '')}>
          <Input id="termEnd" type="date" min={year.startDate} max={year.endDate} {...form.register('endDate')} />
        </FormField>
      </div>
    </FormDialog>
  )
}
