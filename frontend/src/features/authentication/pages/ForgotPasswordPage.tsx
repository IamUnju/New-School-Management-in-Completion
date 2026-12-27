import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { z } from 'zod'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { toast } from '@/core/hooks/useToast'
import { authApi } from '../api/authApi'
import { resetConfirmSchema, type ResetConfirmValues } from '../validation/userSchemas'

const identifierSchema = z.object({ identifier: z.string().trim().min(3, 'validation.identifierRequired') })

/** Password reset with a code sent by SMS to the phone number on the account. */
export default function ForgotPasswordPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [identifier, setIdentifier] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  useDocumentTitle(t('auth.forgotPassword'))

  const first = useForm<{ identifier: string }>({ resolver: zodResolver(identifierSchema), defaultValues: { identifier: '' } })
  const second = useForm<ResetConfirmValues>({ resolver: zodResolver(resetConfirmSchema), defaultValues: { code: '', password: '', confirmPassword: '' } })
  const err = (m?: string) => (m ? t(m) : undefined)

  return (
    <Card>
      <CardHeader>
        <CardTitle>{t('auth.forgotPassword')}</CardTitle>
        <CardDescription>{identifier ? t('auth.resetCodeSent') : t('auth.resetIntro')}</CardDescription>
      </CardHeader>
      <CardContent className="grid gap-4">
        {!identifier ? (
          <form
            className="grid gap-4"
            noValidate
            onSubmit={first.handleSubmit(async (values) => {
              setError(null)
              try {
                await authApi.requestPasswordReset(values.identifier)
                setIdentifier(values.identifier)
              } catch (e) {
                setError(problemMessage(e, t('auth.otpRequestFailed')))
              }
            })}
          >
            <FormField id="resetIdentifier" label={t('auth.resetIdentifier')} error={err(first.formState.errors.identifier?.message)}>
              <Input id="resetIdentifier" autoComplete="username" {...first.register('identifier')} />
            </FormField>
            {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
            <Button type="submit" disabled={first.formState.isSubmitting}>{t('auth.sendCode')}</Button>
          </form>
        ) : (
          <form
            className="grid gap-4"
            noValidate
            onSubmit={second.handleSubmit(async (values) => {
              setError(null)
              try {
                await authApi.confirmPasswordReset({ identifier, code: values.code, newPassword: values.password })
                toast.success(t('auth.resetDone'))
                navigate('/login', { replace: true })
              } catch (e) {
                setError(problemMessage(e, t('auth.otpVerifyFailed')))
              }
            })}
          >
            <FormField id="resetCode" label={t('auth.code')} error={err(second.formState.errors.code?.message)}>
              <Input id="resetCode" inputMode="numeric" autoComplete="one-time-code" maxLength={6} {...second.register('code')} />
            </FormField>
            <FormField id="resetPassword" label={t('users.fields.newPassword')} hint={t('users.passwordHint')} error={err(second.formState.errors.password?.message)}>
              <Input id="resetPassword" type="password" autoComplete="new-password" {...second.register('password')} />
            </FormField>
            <FormField id="resetConfirm" label={t('users.fields.confirmPassword')} error={err(second.formState.errors.confirmPassword?.message)}>
              <Input id="resetConfirm" type="password" autoComplete="new-password" {...second.register('confirmPassword')} />
            </FormField>
            {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
            <Button type="submit" disabled={second.formState.isSubmitting}>{t('auth.setNewPassword')}</Button>
          </form>
        )}
        <Button asChild variant="link">
          <Link to="/login">{t('auth.backToLogin')}</Link>
        </Button>
      </CardContent>
    </Card>
  )
}
