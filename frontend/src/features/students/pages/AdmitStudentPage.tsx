import { useFieldArray, useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Plus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { FormField } from '@/components/forms/FormField'
import { PageHeader } from '@/components/forms/PageHeader'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { todayIso } from '@/core/utils/format'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { studentsApi } from '../api/studentsApi'
import { useStudentMutation } from '../hooks/useStudentMutation'
import { ClassSelect, YearSelect } from '../components/ClassSelect'
import { useDefaultYearId } from '../hooks/useDefaultYearId'
import { GuardianFields } from '../components/GuardianFields'
import { admissionSchema, clean, type AdmissionValues, type GuardianValues } from '../validation/studentSchemas'
import { GENDERS, type AdmitStudentInput, type Gender, type Relationship } from '../types'

const emptyGuardian = (primary: boolean): GuardianValues => ({
  firstName: '', lastName: '', phone: '', email: '', occupation: '', relationship: 'MOTHER',
  primaryContact: primary, feeResponsible: primary,
})

export default function AdmitStudentPage() {
  const { t } = useTranslation()
  useDocumentTitle(t('students.admit'))
  const defaultYear = useDefaultYearId()
  return (
    <div className="grid gap-6">
      <PageHeader title={t('students.admit')} description={t('students.admitIntro')} />
      <SchoolRequired>
        {defaultYear ? <AdmissionForm defaultYear={defaultYear} /> : <p className="text-muted-foreground">{t('students.noYear')}</p>}
      </SchoolRequired>
    </div>
  )
}

function AdmissionForm({ defaultYear }: { defaultYear: string }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const admit = useStudentMutation(studentsApi.admit, 'students.admitted')
  const form = useForm<AdmissionValues>({
    resolver: zodResolver(admissionSchema),
    defaultValues: {
      firstName: '', middleName: '', lastName: '', gender: '', dateOfBirth: '', nationality: 'Tanzanian',
      admissionDate: todayIso(), admissionNumber: '', academicYearId: defaultYear, classId: '', boarder: false,
      region: '', district: '', ward: '', address: '', guardians: [emptyGuardian(true)],
    },
  })
  const { errors } = form.formState
  const guardians = useFieldArray({ control: form.control, name: 'guardians' })
  const yearId = useWatch({ control: form.control, name: 'academicYearId' })
  const classId = useWatch({ control: form.control, name: 'classId' })
  const watched = useWatch({ control: form.control, name: 'guardians' })
  const err = (m?: string) => (m ? t(m) : undefined)

  const makePrimary = (index: number) => watched.forEach((_, i) =>
    form.setValue(`guardians.${i}.primaryContact`, i === index, { shouldValidate: i === index }))

  const submit = form.handleSubmit(async (values) => {
    const body: AdmitStudentInput = {
      student: clean({
        firstName: values.firstName, middleName: values.middleName, lastName: values.lastName,
        gender: (values.gender || undefined) as Gender | undefined, dateOfBirth: values.dateOfBirth,
        nationality: values.nationality, admissionDate: values.admissionDate,
      }),
      admissionNumber: values.admissionNumber || undefined,
      classId: values.classId,
      boarder: values.boarder,
      address: clean({ address: values.address, region: values.region, district: values.district, ward: values.ward }),
      guardians: values.guardians.map((g) => ({
        guardianId: g.guardianId,
        guardian: g.guardianId ? undefined : clean({ firstName: g.firstName, lastName: g.lastName, phone: g.phone, email: g.email, occupation: g.occupation }),
        relationship: g.relationship as Relationship,
        primaryContact: g.primaryContact,
        feeResponsible: g.feeResponsible,
      })),
    }
    const created = await admit.mutateAsync(body)
    navigate(`/admin/students/${created.id}`)
  })

  return (
    <form className="grid gap-4" noValidate onSubmit={submit}>
      <Card>
        <CardHeader><CardTitle>{t('students.sections.student')}</CardTitle></CardHeader>
        <CardContent className="grid gap-3 sm:grid-cols-3">
          <FormField id="adFirst" label={t('students.fields.firstName')} error={err(errors.firstName?.message)}>
            <Input id="adFirst" autoComplete="off" {...form.register('firstName')} />
          </FormField>
          <FormField id="adMiddle" label={t('students.fields.middleName')}>
            <Input id="adMiddle" autoComplete="off" {...form.register('middleName')} />
          </FormField>
          <FormField id="adLast" label={t('students.fields.lastName')} error={err(errors.lastName?.message)}>
            <Input id="adLast" autoComplete="off" {...form.register('lastName')} />
          </FormField>
          <FormField id="adGender" label={t('students.fields.gender')}>
            <Select id="adGender" {...form.register('gender')}>
              <option value="">{t('common.choose')}</option>
              {GENDERS.map((g) => <option key={g} value={g}>{t(`students.gender.${g}`)}</option>)}
            </Select>
          </FormField>
          <FormField id="adBirth" label={t('students.fields.dateOfBirth')} error={err(errors.dateOfBirth?.message)}>
            <Input id="adBirth" type="date" max={todayIso()} {...form.register('dateOfBirth')} />
          </FormField>
          <FormField id="adNation" label={t('students.fields.nationality')}>
            <Input id="adNation" {...form.register('nationality')} />
          </FormField>
        </CardContent>
      </Card>

      <Card>
        <CardHeader><CardTitle>{t('students.sections.admission')}</CardTitle></CardHeader>
        <CardContent className="grid gap-3 sm:grid-cols-3">
          <FormField id="adYear" label={t('students.fields.academicYear')} error={err(errors.academicYearId?.message)}>
            <YearSelect id="adYear" value={yearId} onChange={(value) => {
              form.setValue('academicYearId', value)
              form.setValue('classId', '')
            }} />
          </FormField>
          <FormField id="adClass" label={t('students.fields.class')} error={err(errors.classId?.message)}>
            <ClassSelect id="adClass" yearId={yearId} value={classId} invalid={Boolean(errors.classId)}
                         onChange={(value) => form.setValue('classId', value, { shouldValidate: true })} />
          </FormField>
          <FormField id="adDate" label={t('students.fields.admissionDate')}>
            <Input id="adDate" type="date" {...form.register('admissionDate')} />
          </FormField>
          <FormField id="adNumber" label={t('students.fields.admissionNumber')} hint={t('students.admissionNumberHint')}
                     error={err(errors.admissionNumber?.message)}>
            <Input id="adNumber" autoComplete="off" {...form.register('admissionNumber')} />
          </FormField>
          <label className="flex items-center gap-2 self-end pb-2 text-sm">
            <input type="checkbox" className="size-4 accent-primary" {...form.register('boarder')} />
            {t('students.fields.boarder')}
          </label>
        </CardContent>
      </Card>

      <Card>
        <CardHeader><CardTitle>{t('students.sections.address')}</CardTitle></CardHeader>
        <CardContent className="grid gap-3 sm:grid-cols-4">
          <FormField id="adRegion" label={t('students.fields.region')}><Input id="adRegion" {...form.register('region')} /></FormField>
          <FormField id="adDistrict" label={t('students.fields.district')}><Input id="adDistrict" {...form.register('district')} /></FormField>
          <FormField id="adWard" label={t('students.fields.ward')}><Input id="adWard" {...form.register('ward')} /></FormField>
          <FormField id="adStreet" label={t('students.fields.address')}><Input id="adStreet" {...form.register('address')} /></FormField>
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="flex-row items-center justify-between gap-2">
          <CardTitle>{t('students.sections.guardians')}</CardTitle>
          {guardians.fields.length < 6 && (
            <Button type="button" size="sm" variant="outline" onClick={() => guardians.append(emptyGuardian(false))}>
              <Plus /> {t('students.addGuardian')}
            </Button>
          )}
        </CardHeader>
        <CardContent className="grid gap-3">
          {guardians.fields.map((field, index) => (
            <GuardianFields key={field.id} index={index} register={form.register} setValue={form.setValue}
                            errors={errors.guardians?.[index]} guardianId={watched[index]?.guardianId}
                            phone={watched[index]?.phone ?? ''} primary={Boolean(watched[index]?.primaryContact)}
                            onMakePrimary={() => makePrimary(index)}
                            onRemove={guardians.fields.length > 1 ? () => {
                              const wasPrimary = watched[index]?.primaryContact
                              guardians.remove(index)
                              if (wasPrimary) form.setValue('guardians.0.primaryContact', true)
                            } : undefined} />
          ))}
          {errors.guardians?.root?.message && <p role="alert" className="text-sm text-destructive">{t(errors.guardians.root.message)}</p>}
          {errors.guardians?.message && <p role="alert" className="text-sm text-destructive">{t(errors.guardians.message)}</p>}
        </CardContent>
      </Card>

      {admit.isError && <p role="alert" className="text-sm text-destructive">{problemMessage(admit.error, t('common.failed'))}</p>}
      <div className="flex justify-end gap-2">
        <Button type="button" variant="outline" onClick={() => navigate('/admin/students')}>{t('common.cancel')}</Button>
        <Button type="submit" disabled={admit.isPending}>{admit.isPending ? t('common.pleaseWait') : t('students.admitSubmit')}</Button>
      </div>
    </form>
  )
}
