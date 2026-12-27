import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { FileText, Search, Sparkles } from 'lucide-react'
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
import { formatDate } from '@/core/utils/format'
import { useAcademicYears, useClasses } from '@/features/school/hooks/useSchoolQueries'
import { useDefaultYearId } from '@/features/students/hooks/useDefaultYearId'
import { financeApi } from '../api/financeApi'
import { useFinanceMutation, useInvoice, useInvoices } from '../hooks/useFinanceQueries'
import { INVOICE_STATUSES, type InvoiceGeneration, type InvoiceStatus } from '../types'
import { InvoiceStatusBadge, Money, Pager } from './FinanceUi'

export function InvoicesTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const years = useAcademicYears()
  const yearId = useDefaultYearId()
  const year = years.data?.find((y) => y.id === yearId)
  const [termId, setTermId] = useState('')
  const [status, setStatus] = useState<InvoiceStatus | ''>('')
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const [open, setOpen] = useState<string | null>(null)
  const [generating, setGenerating] = useState(false)
  const invoices = useInvoices({ academicYearId: yearId, termId: termId || undefined, status: status || undefined, q: q.trim() || undefined, page, size: 20 })
  return (
    <div className="grid gap-3">
      <div className="flex flex-wrap items-end gap-2">
        <div className="relative min-w-48 flex-1">
          <Search className="pointer-events-none absolute left-2.5 top-2.5 size-4 text-muted-foreground" />
          <Input className="pl-8" aria-label={t('finance.searchInvoices')} placeholder={t('finance.searchInvoices')} value={q}
                 onChange={(e) => { setQ(e.target.value); setPage(0) }} />
        </div>
        <Select aria-label={t('finance.term')} className="w-40" value={termId} onChange={(e) => { setTermId(e.target.value); setPage(0) }}>
          <option value="">{t('finance.allTerms')}</option>
          {year?.terms.map((term) => <option key={term.id} value={term.id}>{term.name}</option>)}
        </Select>
        <Select aria-label={t('finance.status')} className="w-44" value={status} onChange={(e) => { setStatus(e.target.value as InvoiceStatus | ''); setPage(0) }}>
          <option value="">{t('finance.allStatuses')}</option>
          {INVOICE_STATUSES.map((s) => <option key={s} value={s}>{t(`finance.invoiceStatus.${s}`)}</option>)}
        </Select>
        {can(Permissions.FINANCE_INVOICE_MANAGE) && <Button onClick={() => setGenerating(true)}><Sparkles /> {t('finance.generate.button')}</Button>}
      </div>
      <SimpleTable rows={invoices.data?.content} loading={invoices.isLoading} rowKey={(i) => i.id} empty={t('finance.invoicesEmpty')}
        columns={[
          { key: 'no', header: t('finance.invoice'), cell: (i) => <button type="button" className="font-medium text-primary hover:underline" onClick={() => setOpen(i.id)}>{i.invoiceNumber}</button> },
          { key: 'st', header: t('finance.student'), cell: (i) => <span>{i.studentName}<span className="block text-xs text-muted-foreground">{i.admissionNumber}</span></span> },
          { key: 'term', header: t('finance.term'), className: 'hidden md:table-cell', cell: (i) => i.termName ?? '—' },
          { key: 'due', header: t('finance.dueDate'), className: 'hidden md:table-cell', cell: (i) => formatDate(i.dueDate) },
          { key: 'total', header: t('finance.total'), className: 'text-right', cell: (i) => <Money value={i.totalAmount} /> },
          { key: 'bal', header: t('finance.balance'), className: 'text-right', cell: (i) => <Money value={i.balance} className={Number(i.balance) > 0 ? 'font-medium' : 'text-muted-foreground'} /> },
          { key: 'status', header: t('finance.status'), cell: (i) => <InvoiceStatusBadge status={i.status} /> },
        ]} />
      {invoices.data && <Pager page={page} totalPages={invoices.data.totalPages} total={invoices.data.totalElements} onChange={setPage} />}
      {open && <InvoiceDialog id={open} onClose={() => setOpen(null)} />}
      {generating && yearId && <GenerateDialog yearId={yearId} onClose={() => setGenerating(false)} />}
    </div>
  )
}

export function InvoiceDialog({ id, onClose }: { id: string; onClose: () => void }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const invoice = useInvoice(id)
  const [cancelling, setCancelling] = useState(false)
  const [reason, setReason] = useState('')
  const cancel = useFinanceMutation(() => financeApi.cancelInvoice(id, reason.trim()), 'finance.invoiceCancelled')
  const i = invoice.data
  const canCancel = can(Permissions.FINANCE_INVOICE_MANAGE) && i && i.status !== 'CANCELLED' && Number(i.paidAmount) === 0
  return (
    <FormDialog open wide onOpenChange={(o) => !o && onClose()} title={i ? `${t('finance.invoice')} ${i.invoiceNumber}` : t('finance.invoice')}
                submitLabel={cancelling ? t('finance.cancelInvoice') : t('common.confirm')} pending={cancel.isPending}
                error={cancel.isError ? problemMessage(cancel.error, t('common.failed')) : null}
                onSubmit={async (e) => {
                  e.preventDefault()
                  if (!cancelling) { onClose(); return }
                  if (reason.trim().length < 5) return
                  await cancel.mutateAsync(undefined)
                  onClose()
                }}>
      {!i ? <p className="text-sm text-muted-foreground">{t('common.pleaseWait')}</p> : (
        <div className="grid gap-3 text-sm">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span><span className="font-medium">{i.studentName}</span> · {i.admissionNumber}</span>
            <InvoiceStatusBadge status={i.status} />
          </div>
          <div className="text-muted-foreground">{i.termName ?? t('finance.structures.annual')} · {t('finance.issued')} {formatDate(i.invoiceDate)} · {t('finance.dueDate')} {formatDate(i.dueDate)}</div>
          <table className="w-full">
            <thead><tr className="border-b text-left text-muted-foreground"><th className="py-1.5">{t('finance.category')}</th><th className="py-1.5 text-right">{t('finance.charge')}</th><th className="py-1.5 text-right">{t('finance.discount')}</th><th className="py-1.5 text-right">{t('finance.total')}</th></tr></thead>
            <tbody>
              {i.items?.map((item) => (
                <tr key={item.id} className="border-b last:border-0">
                  <td className="py-1.5">{item.categoryName}</td>
                  <td className="py-1.5 text-right"><Money value={item.unitAmount} /></td>
                  <td className="py-1.5 text-right">{Number(item.discountAmount) > 0 ? <Money value={item.discountAmount} /> : '—'}</td>
                  <td className="py-1.5 text-right"><Money value={item.totalAmount} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="grid grid-cols-3 gap-2 rounded-lg bg-muted/40 p-3">
            <div><div className="text-xs text-muted-foreground">{t('finance.total')}</div><Money className="font-semibold" value={i.totalAmount} /></div>
            <div><div className="text-xs text-muted-foreground">{t('finance.paid')}</div><Money className="font-semibold" value={i.paidAmount} /></div>
            <div><div className="text-xs text-muted-foreground">{t('finance.balance')}</div><Money className="font-semibold" value={i.balance} /></div>
          </div>
          {canCancel && !cancelling && <Button type="button" variant="outline" className="justify-self-start" onClick={() => setCancelling(true)}><FileText /> {t('finance.cancelInvoice')}</Button>}
          {cancelling && (
            <FormField id="ciReason" label={t('finance.reason')} hint={t('finance.cancelHint')}>
              <Textarea id="ciReason" rows={2} value={reason} onChange={(e) => setReason(e.target.value)} />
            </FormField>
          )}
        </div>
      )}
    </FormDialog>
  )
}

function GenerateDialog({ yearId, onClose }: { yearId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const years = useAcademicYears()
  const classes = useClasses(yearId)
  const year = years.data?.find((y) => y.id === yearId)
  const [termId, setTermId] = useState(year?.terms.find((term) => term.status === 'ACTIVE')?.id ?? year?.terms[0]?.id ?? '')
  const [classId, setClassId] = useState('')
  const [result, setResult] = useState<InvoiceGeneration | null>(null)
  const run = useFinanceMutation(() => financeApi.generate({ termId, classId: classId || undefined }), 'finance.generate.done')
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('finance.generate.title')} description={t('finance.generate.hint')}
                submitLabel={result ? t('common.confirm') : t('finance.generate.button')} pending={run.isPending}
                error={run.isError ? problemMessage(run.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (result) { onClose(); return } if (!termId) return; setResult(await run.mutateAsync(undefined)) }}>
      {result ? (
        <ul className="grid gap-1 text-sm">
          <li>{t('finance.generate.created', { count: result.created })} (<Money value={result.totalBilled} />)</li>
          <li className="text-muted-foreground">{t('finance.generate.already', { count: result.alreadyInvoiced })}</li>
          {result.withoutStructure > 0 && <li className="text-destructive">{t('finance.generate.noStructure', { count: result.withoutStructure })}</li>}
          {result.nothingToBill > 0 && <li className="text-muted-foreground">{t('finance.generate.nothing', { count: result.nothingToBill })}</li>}
        </ul>
      ) : (
        <div className="grid gap-3 sm:grid-cols-2">
          <FormField id="gnTerm" label={t('finance.term')}>
            <Select id="gnTerm" value={termId} onChange={(e) => setTermId(e.target.value)}>
              {year?.terms.map((term) => <option key={term.id} value={term.id}>{term.name}</option>)}
            </Select>
          </FormField>
          <FormField id="gnClass" label={t('finance.class')}>
            <Select id="gnClass" value={classId} onChange={(e) => setClassId(e.target.value)}>
              <option value="">{t('finance.allClasses')}</option>
              {classes.data?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </Select>
          </FormField>
        </div>
      )}
    </FormDialog>
  )
}
