import { Link } from 'react-router'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { passwordLoginSchema, type PasswordLoginValues } from '../validation/loginSchemas'
import { useLogin } from '../hooks/useAuthMutations'

export function PasswordLoginForm() {
  const { t } = useTranslation()
  const login = useLogin()
  const form = useForm<PasswordLoginValues>({
    resolver: zodResolver(passwordLoginSchema),
    defaultValues: { identifier: '', password: '' },
  })
  const { errors } = form.formState

  return (
    <form className="grid gap-4" onSubmit={form.handleSubmit((values) => login.mutate(values))} noValidate>
      <FormField id="identifier" label={t('auth.identifier')} error={errors.identifier && t(errors.identifier.message ?? '')}>
        <Input id="identifier" autoComplete="username" aria-invalid={Boolean(errors.identifier)} {...form.register('identifier')} />
      </FormField>
      <FormField id="password" label={t('auth.password')} error={errors.password && t(errors.password.message ?? '')}>
        <Input id="password" type="password" autoComplete="current-password" aria-invalid={Boolean(errors.password)} {...form.register('password')} />
      </FormField>
      {login.isError && (
        <p role="alert" className="text-sm text-destructive">
          {problemMessage(login.error, t('auth.loginFailed'))}
        </p>
      )}
      <Button type="submit" disabled={login.isPending}>
        {login.isPending ? t('common.pleaseWait') : t('auth.signIn')}
      </Button>
      <Link to="/forgot-password" className="text-center text-sm text-primary underline-offset-4 hover:underline">
        {t('auth.forgotPassword')}
      </Link>
    </form>
  )
}
