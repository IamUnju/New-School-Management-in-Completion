import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Input } from '@/components/ui/input'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { toast } from '@/core/hooks/useToast'
import { authApi } from '../api/authApi'
import { changePasswordSchema, type ChangePasswordValues } from '../validation/userSchemas'

export function ChangePasswordDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (open: boolean) => void }) {
  const { t } = useTranslation()
  const change = useMutation({ mutationFn: authApi.changePassword })
  const form = useForm<ChangePasswordValues>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: { currentPassword: '', password: '', confirmPassword: '' },
  })
  const { errors } = form.formState
  const err = (m?: string) => (m ? t(m) : undefined)
  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={t('auth.changePassword')}
      pending={change.isPending}
      error={change.isError ? problemMessage(change.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await change.mutateAsync({ currentPassword: values.currentPassword, newPassword: values.password })
        toast.success(t('auth.passwordChanged'))
        form.reset()
        onOpenChange(false)
      })}
    >
      <FormField id="cpCurrent" label={t('auth.currentPassword')} error={err(errors.currentPassword?.message)}>
        <Input id="cpCurrent" type="password" autoComplete="current-password" {...form.register('currentPassword')} />
      </FormField>
      <FormField id="cpNew" label={t('users.fields.newPassword')} hint={t('users.passwordHint')} error={err(errors.password?.message)}>
        <Input id="cpNew" type="password" autoComplete="new-password" {...form.register('password')} />
      </FormField>
      <FormField id="cpConfirm" label={t('users.fields.confirmPassword')} error={err(errors.confirmPassword?.message)}>
        <Input id="cpConfirm" type="password" autoComplete="new-password" {...form.register('confirmPassword')} />
      </FormField>
    </FormDialog>
  )
}
