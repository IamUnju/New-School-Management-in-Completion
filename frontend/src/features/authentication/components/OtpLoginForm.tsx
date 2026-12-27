import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { normalizeTzPhone } from '@/core/utils/format'
import { otpCodeSchema, phoneSchema, type OtpCodeValues, type PhoneValues } from '../validation/loginSchemas'
import { useRequestOtp, useVerifyOtp } from '../hooks/useAuthMutations'

/** Parent login: phone number, then the 6-digit code sent by SMS (valid 5 minutes). */
export function OtpLoginForm() {
  const { t } = useTranslation()
  const [phone, setPhone] = useState<string | null>(null)
  const requestOtp = useRequestOtp()
  const verifyOtp = useVerifyOtp()

  const phoneForm = useForm<PhoneValues>({ resolver: zodResolver(phoneSchema), defaultValues: { phone: '' } })
  const codeForm = useForm<OtpCodeValues>({ resolver: zodResolver(otpCodeSchema), defaultValues: { code: '' } })

  if (!phone) {
    const { errors } = phoneForm.formState
    return (
      <form
        className="grid gap-4"
        noValidate
        onSubmit={phoneForm.handleSubmit(async (values) => {
          const normalized = normalizeTzPhone(values.phone)
          if (!normalized) return
          await requestOtp.mutateAsync(normalized)
          setPhone(normalized)
        })}
      >
        <FormField id="phone" label={t('auth.phone')} hint={t('auth.phoneHint')} error={errors.phone && t(errors.phone.message ?? '')}>
          <Input id="phone" type="tel" inputMode="tel" autoComplete="tel" placeholder="07XX XXX XXX" {...phoneForm.register('phone')} />
        </FormField>
        {requestOtp.isError && (
          <p role="alert" className="text-sm text-destructive">
            {problemMessage(requestOtp.error, t('auth.otpRequestFailed'))}
          </p>
        )}
        <Button type="submit" disabled={requestOtp.isPending}>
          {requestOtp.isPending ? t('common.pleaseWait') : t('auth.sendCode')}
        </Button>
      </form>
    )
  }

  const { errors } = codeForm.formState
  return (
    <form className="grid gap-4" noValidate onSubmit={codeForm.handleSubmit((values) => verifyOtp.mutate({ phone, code: values.code }))}>
      <p className="text-sm text-muted-foreground">{t('auth.codeSentTo', { phone })}</p>
      <FormField id="code" label={t('auth.code')} error={errors.code && t(errors.code.message ?? '')}>
        <Input id="code" inputMode="numeric" autoComplete="one-time-code" maxLength={6} {...codeForm.register('code')} />
      </FormField>
      {verifyOtp.isError && (
        <p role="alert" className="text-sm text-destructive">
          {problemMessage(verifyOtp.error, t('auth.otpVerifyFailed'))}
        </p>
      )}
      <Button type="submit" disabled={verifyOtp.isPending}>
        {verifyOtp.isPending ? t('common.pleaseWait') : t('auth.verify')}
      </Button>
      <Button type="button" variant="link" onClick={() => setPhone(null)}>
        {t('auth.changePhone')}
      </Button>
    </form>
  )
}
