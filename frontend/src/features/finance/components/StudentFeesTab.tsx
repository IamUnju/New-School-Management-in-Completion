import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { HandCoins, Plus, Printer, Smartphone, Trash2, Undo2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate, todayIso } from '@/core/utils/format'
import type { StudentProfile } from '@/features/students/types'
import { financeApi, openPdf } from '../api/financeApi'
import { useFeeCategories, useFeeProfile, useFinanceMutation, useScholarships, useStatement } from '../hooks/useFinanceQueries'
import type { DiscountType, Payment } from '../types'
import { InvoiceStatusBadge, Money, PaymentStatusBadge, SummaryCard, type PickedStudent } from './FinanceUi'
import { InvoiceDialog } from './InvoicesTab'
import { MobilePaymentDialog, RecordPaymentDialog, ReversalRequestDialog } from './PaymentDialogs'

/** Fees tab of the student profile: control number, statement, invoices, payments and fee settings. */
export function StudentFeesTab({ student }: { student: StudentProfile }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const profile = useFeeProfile(student.id)
  const statement = useStatement(student.id)
  const [dialog, setDialog] = useState<'pay' | 'mobile' | 'optional' | 'discount' | 'award' | null>(null)
  const [invoice, setInvoice] = useState<string | null>(null)
  const [reversing, setReversing] = useState<Payment | null>(null)
  const picked: PickedStudent = { id: student.id, fullName: student.fullName, admissionNumber: student.admissionNumber, className: student.currentEnrollment?.className }
  const p = profile.data
  const s = statement.data
  const currency = p?.currencyCode
  const unsubscribe = useFinanceMutation((id: string) => financeApi.unsubscribe(student.id, id), 'common.deleted')
  const removeDiscount = useFinanceMutation((id: string) => financeApi.removeDiscount(student.id, id), 'common.deleted')
  const endAward = useFinanceMutation((id: string) => financeApi.endAward(student.id, id, todayIso()))
  return (
    <div className="grid gap-5">
      <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
        <SummaryCard label={t('finance.controlNumber')}><span className="font-mono tracking-wide">{p?.controlNumber ?? '…'}</span></SummaryCard>
        <SummaryCard label={t('finance.billed')}><Money value={p?.totalBilled} currency={currency} /></SummaryCard>
        <SummaryCard label={t('finance.paid')} tone="success"><Money value={p?.totalPaid} currency={currency} /></SummaryCard>
        <SummaryCard label={Number(p?.credit ?? 0) > 0 ? t('finance.balanceAndCredit') : t('finance.balance')} tone={Number(p?.balance ?? 0) > 0 ? 'danger' : undefined}>
          <Money value={p?.balance} currency={currency} />
          {Number(p?.credit ?? 0) > 0 && <span className="block text-xs font-normal text-muted-foreground">{t('finance.credit')}: <Money value={p?.credit} currency={currency} /></span>}
        </SummaryCard>
      </div>
      {can(Permissions.FINANCE_PAYMENT_CREATE) && (
        <div className="flex flex-wrap gap-2">
          <Button onClick={() => setDialog('pay')}><HandCoins /> {t('finance.recordPayment')}</Button>
          <Button variant="outline" onClick={() => setDialog('mobile')}><Smartphone /> {t('finance.mobilePayment')}</Button>
        </div>
      )}

      <section className="grid gap-2">
        <h3 className="font-semibold">{t('finance.statement')}</h3>
        <SimpleTable rows={s?.entries} loading={statement.isLoading} rowKey={(e) => `${e.type}-${e.sourceId}`} empty={t('finance.statementEmpty')}
          columns={[
            { key: 'd', header: t('finance.date'), cell: (e) => formatDate(e.date) },
            { key: 'r', header: t('finance.reference'), cell: (e) => <span><span className="font-medium">{e.reference}</span><span className="block text-xs text-muted-foreground">{t(`finance.entry.${e.type}`)} · {e.description}</span></span> },
            { key: 'dr', header: t('finance.debit'), className: 'text-right', cell: (e) => (Number(e.debit) > 0 ? <Money value={e.debit} currency={currency} /> : '') },
            { key: 'cr', header: t('finance.creditColumn'), className: 'text-right', cell: (e) => (Number(e.credit) > 0 ? <Money value={e.credit} currency={currency} /> : '') },
            { key: 'b', header: t('finance.balance'), className: 'text-right', cell: (e) => <Money className="font-medium" value={e.runningBalance} currency={currency} /> },
          ]} />
      </section>

      <div className="grid gap-5 lg:grid-cols-2">
        <section className="grid content-start gap-2">
          <h3 className="font-semibold">{t('finance.tabs.invoices')}</h3>
          <SimpleTable rows={s?.invoices} rowKey={(i) => i.id} empty={t('finance.invoicesEmpty')}
            columns={[
              { key: 'n', header: t('finance.invoice'), cell: (i) => <button type="button" className="font-medium text-primary hover:underline" onClick={() => setInvoice(i.id)}>{i.invoiceNumber}<span className="block text-xs font-normal text-muted-foreground">{i.termName ?? t('finance.structures.annual')}</span></button> },
              { key: 'b', header: t('finance.balance'), className: 'text-right', cell: (i) => <Money value={i.balance} currency={currency} /> },
              { key: 's', header: t('finance.status'), cell: (i) => <InvoiceStatusBadge status={i.status} /> },
            ]} />
        </section>
        <section className="grid content-start gap-2">
          <h3 className="font-semibold">{t('finance.tabs.payments')}</h3>
          <SimpleTable rows={s?.payments} rowKey={(x) => x.id} empty={t('finance.paymentsEmpty')}
            columns={[
              { key: 'r', header: t('finance.receipt'), cell: (x) => <span className="font-medium">{x.receiptNumber}<span className="block text-xs font-normal text-muted-foreground">{x.methodName} · {formatDate(x.paymentDate)}</span></span> },
              { key: 'a', header: t('finance.amount'), className: 'text-right', cell: (x) => <Money value={x.amount} currency={currency} /> },
              { key: 's', header: t('finance.status'), cell: (x) => <span className="grid gap-0.5"><PaymentStatusBadge status={x.status} />{x.reversalPending && <span className="text-xs text-muted-foreground">{t('finance.reversals.waiting')}</span>}</span> },
              { key: 'x', header: '', className: 'w-20 text-right', cell: (x) => (
                <div className="flex justify-end">
                  <Button size="icon" variant="ghost" aria-label={t('finance.printReceipt')} onClick={async () => openPdf(await financeApi.receipt(x.id), `${x.receiptNumber}.pdf`)}><Printer /></Button>
                  {x.status === 'CONFIRMED' && !x.reversalPending && can(Permissions.FINANCE_PAYMENT_CREATE) &&
                    <Button size="icon" variant="ghost" aria-label={t('finance.requestReversal')} onClick={() => setReversing(x)}><Undo2 /></Button>}
                </div>
              ) },
            ]} />
        </section>
      </div>

      <section className="grid gap-3 rounded-xl border bg-card p-4">
        <h3 className="font-semibold">{t('finance.feeSettings')}</h3>
        <Settings title={t('finance.optionalFees')} empty={t('finance.noOptionalFees')} canAdd={can(Permissions.FINANCE_INVOICE_MANAGE)} onAdd={() => setDialog('optional')}
                  rows={(p?.optionalFees ?? []).map((o) => ({ id: o.id, text: o.categoryName, onRemove: can(Permissions.FINANCE_INVOICE_MANAGE) ? () => unsubscribe.mutate(o.id) : undefined }))} />
        <Settings title={t('finance.discounts')} empty={t('finance.noDiscounts')} canAdd={can(Permissions.FINANCE_DISCOUNT_MANAGE)} onAdd={() => setDialog('discount')}
                  rows={(p?.discounts ?? []).map((d) => ({
                    id: d.id,
                    text: `${d.type === 'PERCENTAGE' ? `${Number(d.value)}%` : Number(d.value).toLocaleString()} · ${d.categoryName ?? t('finance.wholeInvoice')} · ${d.reason}`,
                    onRemove: can(Permissions.FINANCE_DISCOUNT_MANAGE) ? () => removeDiscount.mutate(d.id) : undefined,
                  }))} />
        <Settings title={t('finance.scholarships.title')} empty={t('finance.noScholarships')} canAdd={can(Permissions.FINANCE_DISCOUNT_MANAGE)} onAdd={() => setDialog('award')}
                  rows={(p?.scholarships ?? []).map((a) => ({
                    id: a.id,
                    text: `${a.scholarshipName} · ${formatDate(a.effectiveFrom)} – ${a.effectiveTo ? formatDate(a.effectiveTo) : t('finance.openEnded')}`,
                    onRemove: can(Permissions.FINANCE_DISCOUNT_MANAGE) && !a.effectiveTo ? () => endAward.mutate(a.id) : undefined,
                  }))} />
        <p className="text-xs text-muted-foreground">{t('finance.settingsHint')}</p>
      </section>

      {dialog === 'pay' && <RecordPaymentDialog student={picked} onClose={() => setDialog(null)} />}
      {dialog === 'mobile' && <MobilePaymentDialog student={picked} onClose={() => setDialog(null)} />}
      {dialog === 'optional' && <OptionalFeeDialog student={student} onClose={() => setDialog(null)} />}
      {dialog === 'discount' && <DiscountDialog student={student} onClose={() => setDialog(null)} />}
      {dialog === 'award' && <AwardDialog studentId={student.id} onClose={() => setDialog(null)} />}
      {invoice && <InvoiceDialog id={invoice} onClose={() => setInvoice(null)} />}
      {reversing && <ReversalRequestDialog payment={reversing} onClose={() => setReversing(null)} />}
    </div>
  )
}

function Settings({ title, rows, empty, canAdd, onAdd }: { title: string; empty: string; canAdd: boolean; onAdd: () => void; rows: { id: string; text: string; onRemove?: () => void }[] }) {
  const { t } = useTranslation()
  return (
    <div className="grid gap-1">
      <div className="flex items-center justify-between gap-2">
        <span className="text-sm font-medium">{title}</span>
        {canAdd && <Button size="sm" variant="ghost" onClick={onAdd}><Plus /> {t('common.add')}</Button>}
      </div>
      {rows.length === 0 ? <p className="text-sm text-muted-foreground">{empty}</p> : (
        <ul className="grid gap-1">
          {rows.map((r) => (
            <li key={r.id} className="flex items-center justify-between gap-2 rounded-md bg-muted/40 px-3 py-1.5 text-sm">
              <span>{r.text}</span>
              {r.onRemove && <Button size="icon" variant="ghost" aria-label={t('common.remove')} onClick={r.onRemove}><Trash2 /></Button>}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

function OptionalFeeDialog({ student, onClose }: { student: StudentProfile; onClose: () => void }) {
  const { t } = useTranslation()
  const categories = useFeeCategories()
  const [categoryId, setCategoryId] = useState('')
  const yearId = student.currentEnrollment?.academicYearId
  const save = useFinanceMutation(() => financeApi.subscribe(student.id, categoryId, yearId!))
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('finance.addOptionalFee')} description={t('finance.optionalFeeHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!categoryId || !yearId) return; await save.mutateAsync(undefined); onClose() }}>
      {!yearId && <p className="text-sm text-destructive">{t('finance.notEnrolled')}</p>}
      <FormField id="ofCat" label={t('finance.category')}>
        <Select id="ofCat" value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
          <option value="">{t('common.choose')}</option>
          {categories.data?.filter((c) => c.appliesTo === 'OPTIONAL').map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </Select>
      </FormField>
    </FormDialog>
  )
}

function DiscountDialog({ student, onClose }: { student: StudentProfile; onClose: () => void }) {
  const { t } = useTranslation()
  const categories = useFeeCategories()
  const [categoryId, setCategoryId] = useState('')
  const [type, setType] = useState<DiscountType>('PERCENTAGE')
  const [value, setValue] = useState('')
  const [reason, setReason] = useState('')
  const [thisYear, setThisYear] = useState(true)
  const save = useFinanceMutation(() => financeApi.addDiscount(student.id, {
    categoryId: categoryId || undefined, academicYearId: thisYear ? student.currentEnrollment?.academicYearId : undefined,
    type, value: Number(value), reason: reason.trim(),
  }))
  const valid = Number(value) > 0 && (type === 'FIXED' || Number(value) <= 100) && reason.trim()
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('finance.addDiscount')} description={t('finance.discountHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="dcCat" label={t('finance.category')}>
        <Select id="dcCat" value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
          <option value="">{t('finance.wholeInvoice')}</option>
          {categories.data?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </Select>
      </FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="dcType" label={t('finance.discountType')}>
          <Select id="dcType" value={type} onChange={(e) => setType(e.target.value as DiscountType)}>
            <option value="PERCENTAGE">{t('finance.percent')}</option>
            <option value="FIXED">{t('finance.fixedPerInvoice')}</option>
          </Select>
        </FormField>
        <FormField id="dcValue" label={type === 'PERCENTAGE' ? t('finance.percent') : t('finance.amount')}>
          <Input id="dcValue" type="number" min="0" inputMode="decimal" value={value} onChange={(e) => setValue(e.target.value)} />
        </FormField>
      </div>
      <FormField id="dcReason" label={t('finance.reason')}><Input id="dcReason" placeholder={t('finance.discountReasonExample')} value={reason} onChange={(e) => setReason(e.target.value)} /></FormField>
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" className="size-4 accent-primary" checked={thisYear} onChange={(e) => setThisYear(e.target.checked)} /> {t('finance.onlyThisYear')}
      </label>
    </FormDialog>
  )
}

function AwardDialog({ studentId, onClose }: { studentId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const scholarships = useScholarships()
  const [scholarshipId, setScholarshipId] = useState('')
  const [from, setFrom] = useState(todayIso())
  const [to, setTo] = useState('')
  const save = useFinanceMutation(() => financeApi.award(studentId, { scholarshipId, effectiveFrom: from, effectiveTo: to || undefined }))
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('finance.awardScholarship')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!scholarshipId || !from) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="awSch" label={t('finance.scholarships.title')}>
        <Select id="awSch" value={scholarshipId} onChange={(e) => setScholarshipId(e.target.value)}>
          <option value="">{t('common.choose')}</option>
          {scholarships.data?.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
        </Select>
      </FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="awFrom" label={t('finance.from')}><Input id="awFrom" type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></FormField>
        <FormField id="awTo" label={t('finance.to')} hint={t('finance.openEndedHint')}><Input id="awTo" type="date" value={to} onChange={(e) => setTo(e.target.value)} /></FormField>
      </div>
    </FormDialog>
  )
}
