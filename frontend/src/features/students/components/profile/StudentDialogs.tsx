import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { todayIso } from '@/core/utils/format'
import { studentsApi } from '../../api/studentsApi'
import { useStudentMutation } from '../../hooks/useStudentMutation'
import { ClassSelect, YearSelect } from '../ClassSelect'
import { useDefaultYearId } from '../../hooks/useDefaultYearId'
import {
  addressSchema, clean, studentDetailsSchema, type AddressValues, type StudentDetailsValues,
} from '../../validation/studentSchemas'
import { GENDERS, type Gender, type StudentProfile } from '../../types'

interface DialogProps {
  student: StudentProfile
  onClose: () => void
}

export function EditDetailsDialog({ student, onClose }: DialogProps) {
  const { t } = useTranslation()
  const update = useStudentMutation((values: StudentDetailsValues) =>
    studentsApi.update(student.id, clean({ ...values, gender: (values.gender || undefined) as Gender | undefined })))
  const form = useForm<StudentDetailsValues>({
    resolver: zodResolver(studentDetailsSchema),
    defaultValues: {
      firstName: student.firstName, middleName: student.middleName ?? '', lastName: student.lastName,
      gender: student.gender ?? '', dateOfBirth: student.dateOfBirth ?? '', nationality: student.nationality ?? '',
      admissionDate: student.admissionDate ?? '',
    },
  })
  const { errors } = form.formState
  const err = (m?: string) => (m ? t(m) : undefined)
  return (
    <FormDialog open wide onOpenChange={(open) => !open && onClose()} title={t('students.editDetails')}
                pending={update.isPending} error={update.isError ? problemMessage(update.error, t('common.failed')) : null}
                onSubmit={form.handleSubmit(async (values) => { await update.mutateAsync(values); onClose() })}>
      <div className="grid gap-3 sm:grid-cols-3">
        <FormField id="edFirst" label={t('students.fields.firstName')} error={err(errors.firstName?.message)}>
          <Input id="edFirst" {...form.register('firstName')} />
        </FormField>
        <FormField id="edMiddle" label={t('students.fields.middleName')}><Input id="edMiddle" {...form.register('middleName')} /></FormField>
        <FormField id="edLast" label={t('students.fields.lastName')} error={err(errors.lastName?.message)}>
          <Input id="edLast" {...form.register('lastName')} />
        </FormField>
        <FormField id="edGender" label={t('students.fields.gender')}>
          <Select id="edGender" {...form.register('gender')}>
            <option value="">{t('common.choose')}</option>
            {GENDERS.map((g) => <option key={g} value={g}>{t(`students.gender.${g}`)}</option>)}
          </Select>
        </FormField>
        <FormField id="edBirth" label={t('students.fields.dateOfBirth')} error={err(errors.dateOfBirth?.message)}>
          <Input id="edBirth" type="date" max={todayIso()} {...form.register('dateOfBirth')} />
        </FormField>
        <FormField id="edNation" label={t('students.fields.nationality')}><Input id="edNation" {...form.register('nationality')} /></FormField>
        <FormField id="edAdmitted" label={t('students.fields.admissionDate')}>
          <Input id="edAdmitted" type="date" {...form.register('admissionDate')} />
        </FormField>
      </div>
    </FormDialog>
  )
}

export function EditAddressDialog({ student, onClose }: DialogProps) {
  const { t } = useTranslation()
  const update = useStudentMutation((values: AddressValues) => studentsApi.updateAddress(student.id, clean(values)))
  const form = useForm<AddressValues>({
    resolver: zodResolver(addressSchema),
    defaultValues: {
      region: student.address?.region ?? '', district: student.address?.district ?? '',
      ward: student.address?.ward ?? '', address: student.address?.address ?? '',
    },
  })
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('students.editAddress')}
                pending={update.isPending} error={update.isError ? problemMessage(update.error, t('common.failed')) : null}
                onSubmit={form.handleSubmit(async (values) => { await update.mutateAsync(values); onClose() })}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="eaRegion" label={t('students.fields.region')}><Input id="eaRegion" {...form.register('region')} /></FormField>
        <FormField id="eaDistrict" label={t('students.fields.district')}><Input id="eaDistrict" {...form.register('district')} /></FormField>
        <FormField id="eaWard" label={t('students.fields.ward')}><Input id="eaWard" {...form.register('ward')} /></FormField>
        <FormField id="eaStreet" label={t('students.fields.address')}><Input id="eaStreet" {...form.register('address')} /></FormField>
      </div>
    </FormDialog>
  )
}

/** Transferred to another school or dropped out. */
export function LeaveSchoolDialog({ student, onClose }: DialogProps) {
  const { t } = useTranslation()
  const [outcome, setOutcome] = useState<'TRANSFERRED_OUT' | 'DROPPED'>('TRANSFERRED_OUT')
  const [date, setDate] = useState(todayIso())
  const [reason, setReason] = useState('')
  const [touched, setTouched] = useState(false)
  const leave = useStudentMutation(() => studentsApi.leave(student.id, { outcome, date, reason: reason.trim() }))
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('students.leave.title')}
                description={t('students.leave.description', { name: student.fullName })}
                pending={leave.isPending} error={leave.isError ? problemMessage(leave.error, t('common.failed')) : null}
                submitLabel={t('students.leave.submit')}
                onSubmit={async (e) => {
                  e.preventDefault()
                  setTouched(true)
                  if (!reason.trim()) return
                  await leave.mutateAsync(undefined)
                  onClose()
                }}>
      <FormField id="lvOutcome" label={t('students.leave.outcome')}>
        <Select id="lvOutcome" value={outcome} onChange={(e) => setOutcome(e.target.value as typeof outcome)}>
          <option value="TRANSFERRED_OUT">{t('students.status.TRANSFERRED_OUT')}</option>
          <option value="DROPPED">{t('students.status.DROPPED')}</option>
        </Select>
      </FormField>
      <FormField id="lvDate" label={t('students.fields.date')}>
        <Input id="lvDate" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
      </FormField>
      <FormField id="lvReason" label={t('students.fields.reason')} error={touched && !reason.trim() ? t('validation.required') : undefined}>
        <Textarea id="lvReason" value={reason} onChange={(e) => setReason(e.target.value)} />
      </FormField>
    </FormDialog>
  )
}

/** Enroll in a class: re-admission after leaving, or a year without an enrollment. */
export function EnrollDialog({ student, onClose }: DialogProps) {
  const { t } = useTranslation()
  const defaultYear = useDefaultYearId()
  const [yearId, setYearId] = useState<string>()
  const [classId, setClassId] = useState('')
  const [boarder, setBoarder] = useState(false)
  const year = yearId ?? defaultYear
  const enroll = useStudentMutation(() => studentsApi.enroll(student.id, { classId, boarder }))
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('students.enroll.title')}
                description={t('students.enroll.description')}
                pending={enroll.isPending} error={enroll.isError ? problemMessage(enroll.error, t('common.failed')) : null}
                onSubmit={async (e) => {
                  e.preventDefault()
                  if (!classId) return
                  await enroll.mutateAsync(undefined)
                  onClose()
                }}>
      <FormField id="enYear" label={t('students.fields.academicYear')}>
        <YearSelect id="enYear" value={year} onChange={(value) => { setYearId(value); setClassId('') }} />
      </FormField>
      <FormField id="enClass" label={t('students.fields.class')}>
        <ClassSelect id="enClass" yearId={year} value={classId} onChange={setClassId} />
      </FormField>
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" className="size-4 accent-primary" checked={boarder} onChange={(e) => setBoarder(e.target.checked)} />
        {t('students.fields.boarder')}
      </label>
    </FormDialog>
  )
}

export function StudentPortalDialog({ student, onClose }: DialogProps) {
  const { t } = useTranslation()
  const suggested = student.admissionNumber.toLowerCase().replace(/[^a-z0-9._-]/g, '-')
  const [username, setUsername] = useState(suggested)
  const [password, setPassword] = useState('')
  const valid = password.length >= 8 && /[A-Za-z]/.test(password) && /\d/.test(password)
  const create = useStudentMutation(() => studentsApi.createPortalAccount(student.id, { username, password }), 'students.portalCreated')
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('students.portal.studentTitle')}
                description={t('students.portal.studentDescription')}
                pending={create.isPending} error={create.isError ? problemMessage(create.error, t('common.failed')) : null}
                onSubmit={async (e) => {
                  e.preventDefault()
                  if (!valid) return
                  await create.mutateAsync(undefined)
                  onClose()
                }}>
      <FormField id="spUser" label={t('users.fields.username')}>
        <Input id="spUser" value={username} onChange={(e) => setUsername(e.target.value)} />
      </FormField>
      <FormField id="spPass" label={t('users.fields.initialPassword')} hint={t('users.passwordHint')}
                 error={password && !valid ? t('validation.passwordWeak') : undefined}>
        <Input id="spPass" type="password" autoComplete="new-password" value={password} onChange={(e) => setPassword(e.target.value)} />
      </FormField>
    </FormDialog>
  )
}
