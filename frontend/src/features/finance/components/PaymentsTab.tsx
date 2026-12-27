import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Check, Plus, Printer, Search, Undo2, X } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { Textarea } from '@/components/ui/textarea'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDateTime } from '@/core/utils/format'
import { financeApi, openPdf } from '../api/financeApi'
import { useFinanceMutation, usePaymentMethods, usePayments, useReversalRequests } from '../hooks/useFinanceQueries'
import type { Payment, PaymentStatus, ReversalRequest } from '../types'
import { Money, Pager, PaymentStatusBadge } from './FinanceUi'
import { RecordPaymentDialog, ReversalRequestDialog } from './PaymentDialogs'

export function PaymentsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const methods = usePaymentMethods()
  const [q, setQ] = useState('')
  const [status, setStatus] = useState<PaymentStatus | ''>('')
  const [methodId, setMethodId] = useState('')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [page, setPage] = useState(0)
  const [recording, setRecording] = useState(false)
  const [reversing, setReversing] = useState<Payment | null>(null)
  const payments = usePayments({ q: q.trim() || undefined, status: status || undefined, methodId: methodId || undefined, from: from || undefined, to: to || undefined, page, size: 20 })
  const pending = useReversalRequests('PENDING', can(Permissions.FINANCE_PAYMENT_VIEW))
  return (
    <div className="grid gap-4">
      {(pending.data?.length ?? 0) > 0 && <ReversalQueue requests={pending.data!} />}
      <div className="flex flex-wrap items-end gap-2">
        <div className="relative min-w-48 flex-1">
          <Search className="pointer-events-none absolute left-2.5 top-2.5 size-4 text-muted-foreground" />
          <Input className="pl-8" aria-label={t('finance.searchPayments')} placeholder={t('finance.searchPayments')} value={q}
                 onChange={(e) => { setQ(e.target.value); setPage(0) }} />
        </div>
        <Select aria-label={t('finance.method')} className="w-40" value={methodId} onChange={(e) => { setMethodId(e.target.value); setPage(0) }}>
          <option value="">{t('finance.allMethods')}</option>
          {methods.data?.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
        </Select>
        <Select aria-label={t('finance.status')} className="w-36" value={status} onChange={(e) => { setStatus(e.target.value as PaymentStatus | ''); setPage(0) }}>
          <option value="">{t('finance.allStatuses')}</option>
          {(['CONFIRMED', 'REVERSED'] as const).map((s) => <option key={s} value={s}>{t(`finance.paymentStatus.${s}`)}</option>)}
        </Select>
        <Input type="date" aria-label={t('finance.from')} className="w-40" value={from} onChange={(e) => { setFrom(e.target.value); setPage(0) }} />
        <Input type="date" aria-label={t('finance.to')} className="w-40" value={to} onChange={(e) => { setTo(e.target.value); setPage(0) }} />
        {can(Permissions.FINANCE_PAYMENT_CREATE) && <Button onClick={() => setRecording(true)}><Plus /> {t('finance.recordPayment')}</Button>}
      </div>
      <SimpleTable rows={payments.data?.content} loading={payments.isLoading} rowKey={(p) => p.id} empty={t('finance.paymentsEmpty')}
        columns={[
          { key: 'date', header: t('finance.date'), className: 'hidden md:table-cell', cell: (p) => formatDateTime(p.paymentDate) },
          { key: 'rct', header: t('finance.receipt'), cell: (p) => <span className="font-medium">{p.receiptNumber ?? '—'}<span className="block text-xs font-normal text-muted-foreground">{p.reference}</span></span> },
          { key: 'st', header: t('finance.student'), cell: (p) => <span>{p.studentName}<span className="block text-xs text-muted-foreground">{p.admissionNumber}</span></span> },
          { key: 'm', header: t('finance.method'), className: 'hidden md:table-cell', cell: (p) => <span>{p.methodName}{p.automatic && <Badge variant="outline" className="ml-1">{t('finance.automatic')}</Badge>}</span> },
          { key: 'amt', header: t('finance.amount'), className: 'text-right', cell: (p) => <Money value={p.amount} /> },
          { key: 's', header: t('finance.status'), cell: (p) => <PaymentStatusBadge status={p.status} /> },
          {
            key: 'a', header: '', className: 'w-24 text-right', cell: (p) => (
              <div className="flex justify-end">
                {p.receiptNumber && <Button size="icon" variant="ghost" aria-label={t('finance.printReceipt')} onClick={async () => openPdf(await financeApi.receipt(p.id), `${p.receiptNumber}.pdf`)}><Printer /></Button>}
                {p.status === 'CONFIRMED' && can(Permissions.FINANCE_PAYMENT_CREATE) && <Button size="icon" variant="ghost" aria-label={t('finance.requestReversal')} onClick={() => setReversing(p)}><Undo2 /></Button>}
              </div>
            ),
          },
        ]} />
      {payments.data && <Pager page={page} totalPages={payments.data.totalPages} total={payments.data.totalElements} onChange={setPage} />}
      {recording && <RecordPaymentDialog onClose={() => setRecording(false)} />}
      {reversing && <ReversalRequestDialog payment={reversing} onClose={() => setReversing(null)} />}
    </div>
  )
}

function ReversalQueue({ requests }: { requests: ReversalRequest[] }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const [deciding, setDeciding] = useState<{ request: ReversalRequest; approve: boolean } | null>(null)
  return (
    <section className="grid gap-2 rounded-xl border border-amber-300 bg-amber-50 p-4 dark:border-amber-700 dark:bg-amber-950/30">
      <h3 className="font-semibold">{t('finance.reversals.pending', { count: requests.length })}</h3>
      <ul className="grid gap-2">
        {requests.map((r) => (
          <li key={r.id} className="flex flex-wrap items-center justify-between gap-2 text-sm">
            <span>
              <span className="font-medium">{r.receiptNumber}</span> · {r.studentName} · <Money value={r.amount} />
              <span className="block text-muted-foreground">“{r.reason}” — {r.requestedByName}, {formatDateTime(r.requestedAt)}</span>
            </span>
            {can(Permissions.FINANCE_PAYMENT_REVERSE) && (
              <span className="flex gap-1">
                <Button size="sm" variant="destructive" onClick={() => setDeciding({ request: r, approve: true })}><Check /> {t('finance.reversals.approve')}</Button>
                <Button size="sm" variant="outline" onClick={() => setDeciding({ request: r, approve: false })}><X /> {t('finance.reversals.reject')}</Button>
              </span>
            )}
          </li>
        ))}
      </ul>
      {deciding && <DecisionDialog request={deciding.request} approve={deciding.approve} onClose={() => setDeciding(null)} />}
    </section>
  )
}

function DecisionDialog({ request, approve, onClose }: { request: ReversalRequest; approve: boolean; onClose: () => void }) {
  const { t } = useTranslation()
  const [note, setNote] = useState('')
  const decide = useFinanceMutation(() => (approve ? financeApi.approveReversal(request.id, note.trim() || undefined) : financeApi.rejectReversal(request.id, note.trim())),
    approve ? 'finance.reversals.approved' : 'finance.reversals.rejected')
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={approve ? t('finance.reversals.approveTitle') : t('finance.reversals.rejectTitle')}
                description={approve ? t('finance.reversals.approveHint', { receipt: request.receiptNumber }) : undefined}
                submitLabel={approve ? t('finance.reversals.approve') : t('finance.reversals.reject')} pending={decide.isPending}
                error={decide.isError ? problemMessage(decide.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!approve && !note.trim()) return; await decide.mutateAsync(undefined); onClose() }}>
      <FormField id="dcNote" label={approve ? t('finance.reversals.noteOptional') : t('finance.reason')}>
        <Textarea id="dcNote" rows={2} value={note} onChange={(e) => setNote(e.target.value)} />
      </FormField>
    </FormDialog>
  )
}
