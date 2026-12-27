import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { problemMessage } from '@/core/api/axiosClient'
import { normalizeTzPhone } from '@/core/utils/format'
import { financeApi, openPdf } from '../api/financeApi'
import { useFinanceMutation, usePaymentMethods } from '../hooks/useFinanceQueries'
import type { Payment } from '../types'
import { Money, StudentPicker, type PickedStudent } from './FinanceUi'

/** Manual payment entry (cash, bank slip, mobile money seen on a statement). */
export function RecordPaymentDialog({ student, onClose }: { student?: PickedStudent; onClose: () => void }) {
  const { t } = useTranslation()
  const methods = usePaymentMethods()
  const [picked, setPicked] = useState<PickedStudent | null>(student ?? null)
  const [amount, setAmount] = useState('')
  const [methodId, setMethodId] = useState('')
  const [reference, setReference] = useState('')
  const [payerName, setPayerName] = useState('')
  const [payerPhone, setPayerPhone] = useState('')
  const [done, setDone] = useState<Payment | null>(null)
  const method = methods.data?.find((m) => m.id === methodId)
  const save = useFinanceMutation(() => financeApi.record({
    studentId: picked!.id, amount: Number(amount), paymentMethodId: methodId, reference: reference.trim() || undefined,
    payerName: payerName.trim() || undefined, payerPhone: payerPhone.trim() || undefined,
  }), 'finance.paymentRecorded')
  const phoneOk = !payerPhone.trim() || normalizeTzPhone(payerPhone) !== null
  const valid = picked && Number(amount) > 0 && methodId && (method?.code === 'CASH' || reference.trim()) && phoneOk

  if (done) {
    return (
      <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('finance.paymentRecorded')} submitLabel={t('finance.printReceipt')}
                  onSubmit={async (e) => { e.preventDefault(); openPdf(await financeApi.receipt(done.id), `${done.receiptNumber}.pdf`) }}>
        <div className="grid gap-2 text-sm">
          <p><span className="text-muted-foreground">{t('finance.receipt')}:</span> <span className="font-medium">{done.receiptNumber}</span></p>
          <p><span className="text-muted-foreground">{t('finance.amount')}:</span> <Money value={done.amount} /></p>
          {(done.allocations ?? []).map((a) => (
            <p key={a.invoiceId} className="text-muted-foreground">{a.invoiceNumber}: <Money value={a.amount} /></p>
          ))}
          {Number(done.unallocatedAmount) > 0 && <p>{t('finance.creditKept')}: <Money value={done.unallocatedAmount} /></p>}
        </div>
      </FormDialog>
    )
  }
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('finance.recordPayment')} description={t('finance.recordPaymentHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; setDone(await save.mutateAsync(undefined)) }}>
      <FormField id="rpStudent" label={t('finance.student')}><StudentPicker id="rpStudent" value={picked} onChange={setPicked} /></FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="rpAmount" label={t('finance.amount')}>
          <Input id="rpAmount" type="number" min="1" step="0.01" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} />
        </FormField>
        <FormField id="rpMethod" label={t('finance.method')}>
          <Select id="rpMethod" value={methodId} onChange={(e) => setMethodId(e.target.value)}>
            <option value="">{t('common.choose')}</option>
            {methods.data?.filter((m) => m.manualEntry).map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
          </Select>
        </FormField>
      </div>
      <FormField id="rpRef" label={t('finance.reference')} hint={method?.code === 'CASH' ? t('finance.referenceCashHint') : t('finance.referenceHint')}>
        <Input id="rpRef" value={reference} onChange={(e) => setReference(e.target.value)} />
      </FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="rpPayer" label={t('finance.payerName')}><Input id="rpPayer" value={payerName} onChange={(e) => setPayerName(e.target.value)} /></FormField>
        <FormField id="rpPhone" label={t('finance.payerPhone')} error={phoneOk ? undefined : t('validation.phoneInvalid')}>
          <Input id="rpPhone" inputMode="tel" value={payerPhone} onChange={(e) => setPayerPhone(e.target.value)} />
        </FormField>
      </div>
    </FormDialog>
  )
}

/** USSD push to the payer's phone through the payment gateway. */
export function MobilePaymentDialog({ student, onClose }: { student: PickedStudent; onClose: () => void }) {
  const { t } = useTranslation()
  const methods = usePaymentMethods()
  const [amount, setAmount] = useState('')
  const [phone, setPhone] = useState('')
  const [methodCode, setMethodCode] = useState('MPESA')
  const [message, setMessage] = useState<string | null>(null)
  const send = useFinanceMutation(() => financeApi.mobile({ studentId: student.id, amount: Number(amount), phone, methodCode }), 'finance.pushSent')
  const valid = Number(amount) >= 100 && normalizeTzPhone(phone) !== null
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('finance.mobilePayment')} description={t('finance.mobilePaymentHint')}
                pending={send.isPending} error={send.isError ? problemMessage(send.error, t('common.failed')) : null}
                submitLabel={message ? t('common.confirm') : t('finance.sendRequest')}
                onSubmit={async (e) => {
                  e.preventDefault()
                  if (message) { onClose(); return }
                  if (!valid) return
                  const result = await send.mutateAsync(undefined)
                  setMessage(result.status === 'COMPLETED' ? t('finance.pushCompleted', { receipt: result.payment?.receiptNumber }) : t('finance.pushWaiting'))
                }}>
      {message ? <p className="text-sm">{message}</p> : (
        <>
          <p className="text-sm text-muted-foreground">{student.fullName} · {student.admissionNumber}</p>
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField id="mpNet" label={t('finance.network')}>
              <Select id="mpNet" value={methodCode} onChange={(e) => setMethodCode(e.target.value)}>
                {methods.data?.filter((m) => m.mobileMoney).map((m) => <option key={m.code} value={m.code}>{m.name}</option>)}
              </Select>
            </FormField>
            <FormField id="mpAmount" label={t('finance.amount')}>
              <Input id="mpAmount" type="number" min="100" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} />
            </FormField>
          </div>
          <FormField id="mpPhone" label={t('finance.payerPhone')} error={phone && !normalizeTzPhone(phone) ? t('validation.phoneInvalid') : undefined}>
            <Input id="mpPhone" inputMode="tel" placeholder="0754 123 456" value={phone} onChange={(e) => setPhone(e.target.value)} />
          </FormField>
        </>
      )}
    </FormDialog>
  )
}

export function ReversalRequestDialog({ payment, onClose }: { payment: Payment; onClose: () => void }) {
  const { t } = useTranslation()
  const [reason, setReason] = useState('')
  const save = useFinanceMutation(() => financeApi.requestReversal(payment.id, reason.trim()), 'finance.reversalRequested')
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('finance.requestReversal')}
                description={t('finance.requestReversalHint', { receipt: payment.receiptNumber ?? payment.reference })}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (reason.trim().length < 5) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="rvReason" label={t('finance.reason')} hint={t('finance.reasonHint')}>
        <Textarea id="rvReason" rows={3} value={reason} onChange={(e) => setReason(e.target.value)} />
      </FormField>
    </FormDialog>
  )
}
