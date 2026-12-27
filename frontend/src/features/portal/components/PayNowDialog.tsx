import { useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { useTranslation } from 'react-i18next'
import { CheckCircle2, Smartphone } from 'lucide-react'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { Input } from '@/components/ui/input'
import { problemMessage } from '@/core/api/axiosClient'
import { normalizeTzPhone, formatMoney } from '@/core/utils/format'
import { cn } from '@/core/utils/cn'
import type { PaymentMethod } from '@/features/finance/types'
import { usePayNow } from '../hooks/usePortalQueries'
import type { PayNowResult } from '../types'

const schema = z.object({
  amount: z.string().trim().refine((v) => Number(v) >= 100, 'validation.minAmount'),
  phone: z.string().trim().refine((v) => normalizeTzPhone(v) !== null, 'validation.phoneInvalid'),
  methodCode: z.string().min(1, 'validation.required'),
})
type Values = z.infer<typeof schema>

/**
 * Pay now: the parent picks a network, confirms the amount and phone, and approves the USSD prompt on the phone. The
 * payment arrives through the provider's callback; the balance updates by itself once it is confirmed.
 */
export function PayNowDialog({ open, onOpenChange, studentId, methods, suggestedAmount, currency, controlNumber }: {
  open: boolean
  onOpenChange: (open: boolean) => void
  studentId: string
  methods: PaymentMethod[]
  suggestedAmount: number
  currency: string
  controlNumber?: string
}) {
  const { t, i18n } = useTranslation()
  const pay = usePayNow(studentId)
  const [result, setResult] = useState<PayNowResult | null>(null)
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    values: { amount: suggestedAmount > 0 ? String(Math.ceil(suggestedAmount)) : '', phone: '', methodCode: methods[0]?.code ?? '' },
  })
  const close = (next: boolean) => {
    if (!next) {
      setResult(null)
      pay.reset()
    }
    onOpenChange(next)
  }
  const submit = form.handleSubmit(async (values) => {
    setResult(await pay.mutateAsync({ amount: Number(values.amount), phone: values.phone, methodCode: values.methodCode }))
  })
  const method = useWatch({ control: form.control, name: 'methodCode' })
  const err = (name: keyof Values) => {
    const message = form.formState.errors[name]?.message
    return message ? t(message) : undefined
  }

  if (result) {
    return (
      <FormDialog open={open} onOpenChange={close} title={t('portal.fees.payNow')} submitLabel={t('common.close')}
                  onSubmit={(e) => { e.preventDefault(); close(false) }}>
        <div className="grid justify-items-center gap-2 py-2 text-center">
          <CheckCircle2 className="size-10 text-success" />
          <p className="font-medium">{t(result.status === 'COMPLETED' ? 'portal.fees.paid' : 'portal.fees.pushSent')}</p>
          <p className="text-sm text-muted-foreground">{t('portal.fees.pushHint', { control: result.controlNumber })}</p>
        </div>
      </FormDialog>
    )
  }
  return (
    <FormDialog open={open} onOpenChange={close} title={t('portal.fees.payNow')} description={t('portal.fees.payNowIntro')}
                pending={pay.isPending} error={pay.isError ? problemMessage(pay.error, t('common.failed')) : null}
                submitLabel={t('portal.fees.sendRequest')} onSubmit={submit}>
      {methods.length === 0 ? (
        <p className="text-sm text-muted-foreground">{t('portal.fees.noMobileMoney', { control: controlNumber ?? '—' })}</p>
      ) : (
        <>
          <fieldset className="grid gap-2">
            <legend className="mb-1 text-sm font-medium">{t('portal.fees.network')}</legend>
            <div className="grid grid-cols-2 gap-2">
              {methods.map((m) => (
                <label key={m.code} className={cn('flex cursor-pointer items-center gap-2 rounded-lg border p-2 text-sm', method === m.code && 'border-primary bg-primary-soft')}>
                  <input type="radio" value={m.code} {...form.register('methodCode')} className="accent-[var(--color-primary)]" />
                  <Smartphone className="size-4 text-muted-foreground" /> {m.name}
                </label>
              ))}
            </div>
          </fieldset>
          <FormField id="pay-amount" label={t('portal.fees.amount', { currency })} error={err('amount')}
                     hint={suggestedAmount > 0 ? t('portal.fees.balanceHint', { amount: formatMoney(suggestedAmount, currency, i18n.language) }) : undefined}>
            <Input id="pay-amount" type="number" inputMode="numeric" min={100} step={100} {...form.register('amount')} />
          </FormField>
          <FormField id="pay-phone" label={t('portal.fees.phone')} error={err('phone')} hint={t('portal.fees.phoneHint')}>
            <Input id="pay-phone" type="tel" inputMode="tel" autoComplete="tel" placeholder="07XX XXX XXX" {...form.register('phone')} />
          </FormField>
        </>
      )}
    </FormDialog>
  )
}
