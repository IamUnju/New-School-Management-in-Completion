import { useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { Input } from '@/components/ui/input'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { usersApi } from '../api/authApi'
import { useRoles } from '../hooks/useUserQueries'
import { useIdentityMutation } from '../hooks/useIdentityMutation'
import {
  cleanContact, createUserSchema, newPasswordSchema, updateUserSchema, type CreateUserValues, type NewPasswordValues,
  type UpdateUserValues,
} from '../validation/userSchemas'
import { RoleChecklist } from './RoleChecklist'
import type { UserAccount } from '../types'

export function CreateUserDialog({ onClose }: { onClose: () => void }) {
  const { t } = useTranslation()
  const roles = useRoles()
  const create = useIdentityMutation(usersApi.create, 'users.created')
  const form = useForm<CreateUserValues>({
    resolver: zodResolver(createUserSchema),
    defaultValues: { username: '', firstName: '', lastName: '', email: '', phone: '', password: '', roleIds: [] },
  })
  const { errors } = form.formState
  const err = (m?: string) => (m ? t(m) : undefined)
  return (
    <FormDialog
      open
      wide
      onOpenChange={(open) => !open && onClose()}
      title={t('users.create')}
      pending={create.isPending}
      error={create.isError ? problemMessage(create.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await create.mutateAsync(cleanContact(values))
        onClose()
      })}
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="cuFirst" label={t('users.fields.firstName')} error={err(errors.firstName?.message)}>
          <Input id="cuFirst" {...form.register('firstName')} />
        </FormField>
        <FormField id="cuLast" label={t('users.fields.lastName')} error={err(errors.lastName?.message)}>
          <Input id="cuLast" {...form.register('lastName')} />
        </FormField>
        <FormField id="cuUser" label={t('users.fields.username')} hint={t('users.usernameHint')} error={err(errors.username?.message)}>
          <Input id="cuUser" autoComplete="off" {...form.register('username')} />
        </FormField>
        <FormField id="cuPhone" label={t('users.fields.phone')} hint={t('users.phoneHint')} error={err(errors.phone?.message)}>
          <Input id="cuPhone" type="tel" {...form.register('phone')} />
        </FormField>
        <FormField id="cuEmail" label={t('users.fields.email')} error={err(errors.email?.message)}>
          <Input id="cuEmail" type="email" {...form.register('email')} />
        </FormField>
        <FormField id="cuPass" label={t('users.fields.initialPassword')} hint={t('users.passwordHint')} error={err(errors.password?.message)}>
          <Input id="cuPass" type="password" autoComplete="new-password" {...form.register('password')} />
        </FormField>
      </div>
      <Controller
        control={form.control}
        name="roleIds"
        render={({ field }) => <RoleChecklist roles={roles.data ?? []} value={field.value} onChange={field.onChange} />}
      />
      {errors.roleIds && <p className="text-sm text-destructive">{err(errors.roleIds.message)}</p>}
    </FormDialog>
  )
}

export function EditUserDialog({ user, onClose }: { user: UserAccount; onClose: () => void }) {
  const { t } = useTranslation()
  const update = useIdentityMutation((values: UpdateUserValues) => usersApi.update(user.id, cleanContact(values)))
  const form = useForm<UpdateUserValues>({
    resolver: zodResolver(updateUserSchema),
    defaultValues: { firstName: user.firstName ?? '', lastName: user.lastName ?? '', email: user.email ?? '', phone: user.phone ?? '' },
  })
  const { errors } = form.formState
  const err = (m?: string) => (m ? t(m) : undefined)
  return (
    <FormDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title={t('users.edit', { username: user.username })}
      pending={update.isPending}
      error={update.isError ? problemMessage(update.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await update.mutateAsync(values)
        onClose()
      })}
    >
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="euFirst" label={t('users.fields.firstName')} error={err(errors.firstName?.message)}>
          <Input id="euFirst" {...form.register('firstName')} />
        </FormField>
        <FormField id="euLast" label={t('users.fields.lastName')} error={err(errors.lastName?.message)}>
          <Input id="euLast" {...form.register('lastName')} />
        </FormField>
      </div>
      <FormField id="euPhone" label={t('users.fields.phone')} error={err(errors.phone?.message)}>
        <Input id="euPhone" type="tel" {...form.register('phone')} />
      </FormField>
      <FormField id="euEmail" label={t('users.fields.email')} error={err(errors.email?.message)}>
        <Input id="euEmail" type="email" {...form.register('email')} />
      </FormField>
    </FormDialog>
  )
}

export function UserRolesDialog({ user, onClose }: { user: UserAccount; onClose: () => void }) {
  const { t } = useTranslation()
  const roles = useRoles()
  const [selected, setSelected] = useState(user.roles.map((role) => role.id))
  const assign = useIdentityMutation((roleIds: string[]) => usersApi.assignRoles(user.id, roleIds))
  return (
    <FormDialog
      open
      wide
      onOpenChange={(open) => !open && onClose()}
      title={t('users.rolesFor', { username: user.username })}
      description={t('users.rolesHint')}
      pending={assign.isPending}
      error={assign.isError ? problemMessage(assign.error, t('common.failed')) : null}
      onSubmit={async (event) => {
        event.preventDefault()
        if (selected.length === 0) return
        await assign.mutateAsync(selected)
        onClose()
      }}
    >
      <RoleChecklist roles={roles.data ?? []} value={selected} onChange={setSelected} />
    </FormDialog>
  )
}

export function ResetPasswordDialog({ user, onClose }: { user: UserAccount; onClose: () => void }) {
  const { t } = useTranslation()
  const reset = useIdentityMutation((password: string) => usersApi.resetPassword(user.id, password), 'users.passwordReset')
  const form = useForm<NewPasswordValues>({ resolver: zodResolver(newPasswordSchema), defaultValues: { password: '', confirmPassword: '' } })
  const { errors } = form.formState
  const err = (m?: string) => (m ? t(m) : undefined)
  return (
    <FormDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title={t('users.resetPasswordFor', { username: user.username })}
      description={t('users.resetPasswordHint')}
      pending={reset.isPending}
      error={reset.isError ? problemMessage(reset.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await reset.mutateAsync(values.password)
        onClose()
      })}
    >
      <FormField id="rpPass" label={t('users.fields.newPassword')} hint={t('users.passwordHint')} error={err(errors.password?.message)}>
        <Input id="rpPass" type="password" autoComplete="new-password" {...form.register('password')} />
      </FormField>
      <FormField id="rpConfirm" label={t('users.fields.confirmPassword')} error={err(errors.confirmPassword?.message)}>
        <Input id="rpConfirm" type="password" autoComplete="new-password" {...form.register('confirmPassword')} />
      </FormField>
    </FormDialog>
  )
}
