import { useEffect } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { Skeleton } from '@/components/ui/skeleton'
import { FormField } from '@/components/forms/FormField'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { schoolApi } from '../api/schoolApi'
import { schoolKeys, useCurrentSchool, useSchoolMutation } from '../hooks/useSchoolQueries'
import { schoolDetailsSchema, type SchoolDetailsValues } from '../validation/schoolSchemas'
import { SCHOOL_TYPES } from '../types'

export function SchoolProfileTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const editable = can(Permissions.SCHOOL_MANAGE)
  const school = useCurrentSchool()
  const save = useSchoolMutation(schoolApi.update, (s) => [schoolKeys.profile(s)])
  const form = useForm<SchoolDetailsValues>({ resolver: zodResolver(schoolDetailsSchema) })
  const { errors } = form.formState

  useEffect(() => {
    if (school.data) {
      form.reset({
        name: school.data.name,
        registrationNumber: school.data.registrationNumber ?? '',
        schoolType: school.data.schoolType ?? 'PRIVATE',
        email: school.data.email ?? '',
        phone: school.data.phone ?? '',
        address: school.data.address ?? '',
      })
    }
  }, [school.data, form])

  if (school.isLoading) return <Skeleton className="h-64 w-full" />
  if (!school.data) return null

  return (
    <Card>
      <CardHeader className="flex-row items-center justify-between">
        <CardTitle>{t('school.profile.title')}</CardTitle>
        <span className="rounded-md bg-muted px-2 py-1 font-mono text-xs">{school.data.code}</span>
      </CardHeader>
      <CardContent>
        <form className="grid gap-4 md:grid-cols-2" noValidate onSubmit={form.handleSubmit((values) => save.mutate(values))}>
          <FormField id="name" label={t('school.fields.name')} error={errors.name && t(errors.name.message ?? '')} className="md:col-span-2">
            <Input id="name" disabled={!editable} {...form.register('name')} />
          </FormField>
          <FormField id="schoolType" label={t('school.fields.type')}>
            <Select id="schoolType" disabled={!editable} {...form.register('schoolType')}>
              {SCHOOL_TYPES.map((type) => (
                <option key={type} value={type}>{t(`school.types.${type}`)}</option>
              ))}
            </Select>
          </FormField>
          <FormField id="registrationNumber" label={t('school.fields.registrationNumber')}>
            <Input id="registrationNumber" disabled={!editable} {...form.register('registrationNumber')} />
          </FormField>
          <FormField id="email" label={t('school.fields.email')} error={errors.email && t(errors.email.message ?? '')}>
            <Input id="email" type="email" disabled={!editable} {...form.register('email')} />
          </FormField>
          <FormField id="phone" label={t('school.fields.phone')} error={errors.phone && t(errors.phone.message ?? '')}>
            <Input id="phone" type="tel" disabled={!editable} {...form.register('phone')} />
          </FormField>
          <FormField id="address" label={t('school.fields.address')} className="md:col-span-2">
            <Textarea id="address" disabled={!editable} {...form.register('address')} />
          </FormField>
          <p className="text-sm text-muted-foreground md:col-span-2">
            {t('school.profile.currency', { currency: school.data.currencyCode })}
          </p>
          {editable && (
            <div className="md:col-span-2">
              <Button type="submit" disabled={save.isPending}>{t('common.save')}</Button>
            </div>
          )}
        </form>
      </CardContent>
    </Card>
  )
}
