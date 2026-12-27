import { useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { hrApi } from '../api/hrApi'
import { useDepartments, useHrMutation, usePositions } from '../hooks/useHrQueries'
import { employeeSchema, loginSchema, type EmployeeValues, type LoginValues } from '../validation/hrSchemas'
import type { Employee, EmployeeInput } from '../types'

const blank = (v?: string) => (v ? v : undefined)

function toInput(v: EmployeeValues): EmployeeInput {
  return {
    firstName: v.firstName, middleName: blank(v.middleName), lastName: v.lastName, gender: blank(v.gender),
    dateOfBirth: blank(v.dateOfBirth), phone: blank(v.phone), email: blank(v.email), departmentId: blank(v.departmentId),
    positionId: blank(v.positionId), employmentDate: blank(v.employmentDate),
    teacher: v.isTeacher ? {
      registrationNumber: blank(v.registrationNumber), specialization: blank(v.specialization), maxPeriodsPerWeek: v.maxPeriodsPerWeek,
    } : undefined,
    bankName: blank(v.bankName), bankAccountNumber: blank(v.bankAccountNumber), tinNumber: blank(v.tinNumber),
    nssfNumber: blank(v.nssfNumber),
  }
}

/** Create or edit an employee, including the teacher profile. */
export function EmployeeDialog({ employee, onClose }: { employee?: Employee; onClose: () => void }) {
  const { t } = useTranslation()
  const departments = useDepartments()
  const positions = usePositions()
  const save = useHrMutation(async (values: EmployeeValues) => {
    if (!employee) return hrApi.create(toInput(values))
    const updated = await hrApi.update(employee.id, toInput(values))
    return !values.isTeacher && employee.teacher ? hrApi.removeTeacher(employee.id) : updated
  }, employee ? 'common.saved' : 'hr.created')
  const form = useForm<EmployeeValues>({
    resolver: zodResolver(employeeSchema),
    defaultValues: {
      firstName: employee?.firstName ?? '', middleName: employee?.middleName ?? '', lastName: employee?.lastName ?? '',
      gender: employee?.gender ?? '', dateOfBirth: employee?.dateOfBirth ?? '', phone: employee?.phone ?? '',
      email: employee?.email ?? '', departmentId: employee?.departmentId ?? '', positionId: employee?.positionId ?? '',
      employmentDate: employee?.employmentDate ?? '', isTeacher: employee ? Boolean(employee.teacher) : true,
      registrationNumber: employee?.teacher?.registrationNumber ?? '', specialization: employee?.teacher?.specialization ?? '',
      maxPeriodsPerWeek: employee?.teacher?.maxPeriodsPerWeek,
      bankName: employee?.bankName ?? '', bankAccountNumber: employee?.bankAccountNumber ?? '',
      tinNumber: employee?.tinNumber ?? '', nssfNumber: employee?.nssfNumber ?? '',
    },
  })
  const isTeacher = useWatch({ control: form.control, name: 'isTeacher' })
  const { errors } = form.formState
  const err = (m?: string) => (m ? t(m) : undefined)
  return (
    <FormDialog open wide onOpenChange={(open) => !open && onClose()} title={employee ? t('hr.edit') : t('hr.create')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={form.handleSubmit(async (values) => { await save.mutateAsync(values); onClose() })}>
      <div className="grid gap-3 sm:grid-cols-3">
        <FormField id="emFirst" label={t('students.fields.firstName')} error={err(errors.firstName?.message)}>
          <Input id="emFirst" {...form.register('firstName')} />
        </FormField>
        <FormField id="emMiddle" label={t('students.fields.middleName')}><Input id="emMiddle" {...form.register('middleName')} /></FormField>
        <FormField id="emLast" label={t('students.fields.lastName')} error={err(errors.lastName?.message)}>
          <Input id="emLast" {...form.register('lastName')} />
        </FormField>
        <FormField id="emGender" label={t('students.fields.gender')}>
          <Select id="emGender" {...form.register('gender')}>
            <option value="">{t('common.choose')}</option>
            <option value="FEMALE">{t('hr.gender.FEMALE')}</option>
            <option value="MALE">{t('hr.gender.MALE')}</option>
          </Select>
        </FormField>
        <FormField id="emPhone" label={t('students.fields.phone')} error={err(errors.phone?.message)}>
          <Input id="emPhone" type="tel" {...form.register('phone')} />
        </FormField>
        <FormField id="emEmail" label={t('students.fields.email')} error={err(errors.email?.message)}>
          <Input id="emEmail" type="email" {...form.register('email')} />
        </FormField>
        <FormField id="emDept" label={t('hr.fields.department')}>
          <Select id="emDept" {...form.register('departmentId')}>
            <option value="">—</option>
            {departments.data?.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          </Select>
        </FormField>
        <FormField id="emPos" label={t('hr.fields.position')}>
          <Select id="emPos" {...form.register('positionId')}>
            <option value="">—</option>
            {positions.data?.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </Select>
        </FormField>
        <FormField id="emSince" label={t('hr.fields.employmentDate')}>
          <Input id="emSince" type="date" {...form.register('employmentDate')} />
        </FormField>
      </div>
      <div className="grid gap-3 sm:grid-cols-4">
        <FormField id="emBank" label={t('hr.fields.bankName')} error={err(errors.bankName?.message)}><Input id="emBank" {...form.register('bankName')} /></FormField>
        <FormField id="emAccount" label={t('hr.fields.bankAccount')} error={err(errors.bankAccountNumber?.message)}><Input id="emAccount" {...form.register('bankAccountNumber')} /></FormField>
        <FormField id="emTin" label={t('hr.fields.tin')}><Input id="emTin" {...form.register('tinNumber')} /></FormField>
        <FormField id="emNssf" label={t('hr.fields.nssf')}><Input id="emNssf" {...form.register('nssfNumber')} /></FormField>
      </div>
      <label className="flex items-center gap-2 text-sm font-medium">
        <input type="checkbox" className="size-4 accent-primary" {...form.register('isTeacher')} /> {t('hr.isTeacher')}
      </label>
      {isTeacher && (
        <div className="grid gap-3 rounded-lg border p-3 sm:grid-cols-3">
          <FormField id="emReg" label={t('hr.fields.registrationNumber')}><Input id="emReg" {...form.register('registrationNumber')} /></FormField>
          <FormField id="emSpec" label={t('hr.fields.specialization')}><Input id="emSpec" {...form.register('specialization')} /></FormField>
          <FormField id="emMax" label={t('hr.fields.maxPeriods')} hint={t('hr.maxPeriodsHint')} error={err(errors.maxPeriodsPerWeek?.message)}>
            <Input id="emMax" type="number" min={1} max={60}
                   {...form.register('maxPeriodsPerWeek', { setValueAs: (v) => (v === '' || v == null ? undefined : Number(v)) })} />
          </FormField>
        </div>
      )}
    </FormDialog>
  )
}

/** Creates a login with the Teacher role for the employee. */
export function EmployeeLoginDialog({ employee, onClose }: { employee: Employee; onClose: () => void }) {
  const { t } = useTranslation()
  const create = useHrMutation((values: LoginValues) => hrApi.createLogin(employee.id, values), 'hr.loginCreated')
  const suggested = `${employee.firstName}.${employee.lastName}`.toLowerCase().replace(/[^a-z0-9._-]/g, '')
  const form = useForm<LoginValues>({ resolver: zodResolver(loginSchema), defaultValues: { username: suggested, password: '' } })
  const { errors } = form.formState
  const err = (m?: string) => (m ? t(m) : undefined)
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('hr.createLogin')}
                description={t('hr.createLoginHint', { name: employee.fullName })}
                pending={create.isPending} error={create.isError ? problemMessage(create.error, t('common.failed')) : null}
                onSubmit={form.handleSubmit(async (values) => { await create.mutateAsync(values); onClose() })}>
      <FormField id="elUser" label={t('users.fields.username')} error={err(errors.username?.message)}>
        <Input id="elUser" autoComplete="off" {...form.register('username')} />
      </FormField>
      <FormField id="elPass" label={t('users.fields.initialPassword')} hint={t('users.passwordHint')} error={err(errors.password?.message)}>
        <Input id="elPass" type="password" autoComplete="new-password" {...form.register('password')} />
      </FormField>
    </FormDialog>
  )
}
