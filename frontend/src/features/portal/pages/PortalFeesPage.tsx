import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Copy, FileDown, Smartphone } from 'lucide-react'
import { PageHeader } from '@/components/forms/PageHeader'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { toast } from '@/core/hooks/useToast'
import { formatDate, formatDateTime, formatMoney } from '@/core/utils/format'
import { saveBlob } from '@/features/examinations/api/resultsApi'
import type { Payment } from '@/features/finance/types'
import { portalApi } from '../api/portalApi'
import { PayNowDialog } from '../components/PayNowDialog'
import { CardsSkeleton, ChildSwitcher, Fact, LoadError, NoChildren, Notice, Section } from '../components/PortalBits'
import { useChildFees, useSelectedChild } from '../hooks/usePortalQueries'

/** Balance (debt to pay), control number, pay now (parents), invoices and payments with receipt downloads. */
export default function PortalFeesPage({ canPay }: { canPay: boolean }) {
  const { t, i18n } = useTranslation()
  useDocumentTitle(t('portal.fees.title'))
  const { children, list, selected, selectChild } = useSelectedChild()
  const fees = useChildFees(selected?.studentId)
  const [paying, setPaying] = useState(false)
  const s = fees.data?.statement
  const currency = s?.currencyCode ?? 'TZS'
  const money = (v: string | number | null | undefined) => formatMoney(v, currency, i18n.language)

  const copyControl = async () => {
    if (!s?.controlNumber) return
    try {
      await navigator.clipboard.writeText(s.controlNumber)
      toast.success(t('portal.fees.copied'))
    } catch {
      toast.error(t('common.failed'))
    }
  }

  return (
    <div className="grid gap-4">
      <PageHeader title={t('portal.fees.title')} description={selected?.fullName} />
      <ChildSwitcher list={list} selectedId={selected?.studentId} onSelect={selectChild} />
      {children.isSuccess && list.length === 0 && <NoChildren />}
      {fees.isPending && selected && <CardsSkeleton />}
      {fees.isError && <LoadError error={fees.error} />}
      {s && selected && (
        <>
          <section className="grid gap-3 rounded-xl border bg-card p-4 shadow-sm">
            <p className="text-xs font-medium uppercase tracking-wide text-muted-foreground">{t('portal.fees.balance')}</p>
            <p className="text-3xl font-bold tabular-nums">{money(s.balance)}</p>
            {Number(s.credit) > 0 && <p className="text-sm text-success">{t('portal.fees.credit', { amount: money(s.credit) })}</p>}
            <Fact label={t('portal.fees.totalBilled')} value={money(s.totalBilled)} />
            <Fact label={t('portal.fees.totalPaid')} value={money(s.totalPaid)} />
            <div className="flex items-center justify-between gap-2 rounded-lg bg-muted/50 p-3">
              <span>
                <span className="block text-xs text-muted-foreground">{t('portal.fees.controlNumber')}</span>
                <span className="font-mono text-lg font-semibold tracking-wider">{s.controlNumber}</span>
              </span>
              <Button variant="ghost" size="icon" onClick={copyControl} aria-label={t('portal.fees.copy')}><Copy /></Button>
            </div>
            <p className="text-xs text-muted-foreground">{t('portal.fees.controlHint')}</p>
            {canPay && Number(s.balance) > 0 && (
              <Button size="lg" onClick={() => setPaying(true)}><Smartphone /> {t('portal.fees.payNow')}</Button>
            )}
          </section>

          <Section title={t('portal.fees.invoices')}>
            {s.invoices.length === 0 && <p className="text-sm text-muted-foreground">{t('portal.fees.noInvoices')}</p>}
            <ul className="grid gap-2">
              {s.invoices.map((inv) => (
                <li key={inv.id} className="grid gap-1 rounded-lg border p-3">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-medium">{inv.termName ?? inv.invoiceNumber}</span>
                    <Badge variant={inv.status === 'PAID' ? 'success' : inv.status === 'PARTIALLY_PAID' ? 'secondary' : 'outline'}>
                      {t(`finance.invoiceStatus.${inv.status}`)}
                    </Badge>
                  </div>
                  <Fact label={inv.invoiceNumber} value={money(inv.totalAmount)} />
                  <Fact label={t('portal.fees.remaining')} value={money(inv.balance)} strong={Number(inv.balance) > 0} />
                  {inv.dueDate && <p className="text-xs text-muted-foreground">{t('portal.fees.due', { date: formatDate(inv.dueDate, i18n.language) })}</p>}
                </li>
              ))}
            </ul>
          </Section>

          <Section title={t('portal.fees.payments')}>
            {s.payments.length === 0 && <p className="text-sm text-muted-foreground">{t('portal.fees.noPayments')}</p>}
            <ul className="grid gap-2">
              {s.payments.map((p) => <PaymentRow key={p.id} studentId={selected.studentId} payment={p} money={money} />)}
            </ul>
          </Section>

          {canPay && (
            <PayNowDialog open={paying} onOpenChange={setPaying} studentId={selected.studentId} methods={fees.data?.mobileMethods ?? []}
                          suggestedAmount={Number(s.balance)} currency={currency} controlNumber={s.controlNumber} />
          )}
        </>
      )}
      {!s && fees.isSuccess && <Notice>{t('portal.fees.noInvoices')}</Notice>}
    </div>
  )
}

function PaymentRow({ studentId, payment: p, money }: { studentId: string; payment: Payment; money: (v: string | number) => string }) {
  const { t, i18n } = useTranslation()
  const [busy, setBusy] = useState(false)
  const download = async () => {
    setBusy(true)
    try {
      saveBlob(await portalApi.receipt(studentId, p.id), `${p.receiptNumber ?? 'receipt'}.pdf`)
    } catch (error) {
      toast.error(problemMessage(error, t('common.failed')))
    } finally {
      setBusy(false)
    }
  }
  return (
    <li className="flex items-center justify-between gap-3 rounded-lg border p-3">
      <span className="min-w-0">
        <span className="block font-medium tabular-nums">{money(p.amount)}</span>
        <span className="block truncate text-xs text-muted-foreground">{p.methodName} · {formatDateTime(p.paymentDate, i18n.language)}</span>
        {p.status === 'REVERSED' && <Badge variant="destructive" className="mt-1">{t('finance.paymentStatus.REVERSED')}</Badge>}
      </span>
      {p.receiptNumber && p.status === 'CONFIRMED' && (
        <Button variant="outline" size="sm" disabled={busy} onClick={download} aria-label={t('portal.fees.receipt')}>
          <FileDown /> {t('portal.fees.receipt')}
        </Button>
      )}
    </li>
  )
}
