import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Banknote, Calculator, CheckCircle2, FileDown, FileSpreadsheet, Plus, Undo2, XCircle } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { toast } from '@/core/hooks/useToast'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate, formatMoney } from '@/core/utils/format'
import { openPdf } from '@/features/finance/api/financeApi'
import { saveFile } from '@/features/human-resources/api/hrApi'
import { payrollApi } from '../api/payrollApi'
import { usePayrollMutation, usePayrollQuery } from '../hooks/usePayrollQueries'
import type { Period, RunStatus, RunSummary } from '../types'

const VARIANT: Record<RunStatus, 'secondary' | 'default' | 'success' | 'outline' | 'destructive'> = {
  DRAFT: 'outline', CALCULATED: 'secondary', APPROVED: 'default', PAID: 'success', CANCELLED: 'destructive',
}

export function RunStatusBadge({ status }: { status: RunStatus }) {
  const { t } = useTranslation()
  return <Badge variant={VARIANT[status]}>{t(`payroll.status.${status}`)}</Badge>
}

/** Pay months and their payroll: calculate → approve (another person) → pay; payslips, bank file, statutory totals. */
export function RunsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const periods = usePayrollQuery(['periods'], payrollApi.periods)
  const [adding, setAdding] = useState(false)
  const [selected, setSelected] = useState<string>()
  const period = periods.data?.find((p) => p.id === selected) ?? periods.data?.[0]
  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap items-center gap-2">
        {periods.data?.map((p) => (
          <button key={p.id} type="button" onClick={() => setSelected(p.id)}
                  className={`rounded-lg border px-3 py-2 text-left text-sm ${period?.id === p.id ? 'border-primary bg-primary/5' : 'bg-card hover:bg-muted'}`}>
            <span className="font-medium">{p.name}</span>
            <span className="block text-xs text-muted-foreground">{t(`payroll.periodStatus.${p.status}`)}{p.runs[0] ? ` · ${t(`payroll.status.${p.runs[0].status}`)}` : ''}</span>
          </button>
        ))}
        {can(Permissions.PAYROLL_MANAGE) && <Button variant="outline" onClick={() => setAdding(true)}><Plus /> {t('payroll.addMonth')}</Button>}
      </div>
      {periods.data?.length === 0 && <p className="rounded-xl border bg-card p-6 text-center text-sm text-muted-foreground">{t('payroll.noMonths')}</p>}
      {period && <PeriodDetail key={period.id} period={period} />}
      {adding && <PeriodDialog onClose={() => setAdding(false)} />}
    </div>
  )
}

function PeriodDialog({ onClose }: { onClose: () => void }) {
  const { t } = useTranslation()
  const now = new Date()
  const [year, setYear] = useState(String(now.getFullYear()))
  const [month, setMonth] = useState(String(now.getMonth() + 1))
  const save = usePayrollMutation(() => payrollApi.createPeriod({ year: Number(year), month: Number(month) }))
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('payroll.addMonth')} description={t('payroll.addMonthHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="pmMonth" label={t('payroll.month')}>
          <Select id="pmMonth" value={month} onChange={(e) => setMonth(e.target.value)}>
            {Array.from({ length: 12 }, (_, i) => <option key={i} value={i + 1}>{new Date(2000, i, 1).toLocaleString(undefined, { month: 'long' })}</option>)}
          </Select>
        </FormField>
        <FormField id="pmYear" label={t('hr.year')}><Input id="pmYear" type="number" value={year} onChange={(e) => setYear(e.target.value)} /></FormField>
      </div>
    </FormDialog>
  )
}

function PeriodDetail({ period }: { period: Period }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.PAYROLL_MANAGE)
  const approver = can(Permissions.PAYROLL_APPROVE)
  const run = period.runs.find((r) => r.status !== 'CANCELLED')
  const [days, setDays] = useState(String(period.workingDays))
  const [warnings, setWarnings] = useState<string[]>([])
  const [paying, setPaying] = useState<RunSummary | null>(null)
  const setWorking = usePayrollMutation(() => payrollApi.setWorkingDays(period.id, Number(days)))
  const create = usePayrollMutation(() => payrollApi.createRun(period.id), 'payroll.runCreated')
  const calculate = usePayrollMutation((id: string) => payrollApi.calculate(id), 'payroll.calculated')
  const approve = usePayrollMutation((id: string) => payrollApi.approve(id), 'payroll.approved')
  const reopen = usePayrollMutation((id: string) => payrollApi.reopen(id), 'payroll.reopened')
  const cancel = usePayrollMutation((id: string) => payrollApi.cancel(id), 'payroll.cancelled')
  const locked = run && (run.status === 'APPROVED' || run.status === 'PAID')
  return (
    <section className="grid gap-4">
      <div className="grid gap-3 rounded-xl border bg-card p-4">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h3 className="text-lg font-semibold">{period.name}</h3>
            <p className="text-sm text-muted-foreground">{formatDate(period.startDate)} – {formatDate(period.endDate)}</p>
          </div>
          {run && <RunStatusBadge status={run.status} />}
        </div>
        <div className="flex flex-wrap items-end gap-2">
          <FormField id="pdDays" label={t('payroll.workingDays')} hint={t('payroll.workingDaysHint')}>
            <Input id="pdDays" className="w-24" type="number" min="1" max="31" value={days} disabled={!manage || Boolean(locked)}
                   onChange={(e) => setDays(e.target.value)} />
          </FormField>
          {manage && !locked && String(period.workingDays) !== days && <Button variant="outline" onClick={() => setWorking.mutate(undefined)}>{t('common.save')}</Button>}
        </div>
        {run && run.status !== 'DRAFT' && (
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-5">
            <Total label={t('payroll.employees')} value={String(run.employees)} />
            <Total label={t('payroll.gross')} value={formatMoney(run.totalGross)} />
            <Total label={t('payroll.deductions')} value={formatMoney(run.totalDeductions)} />
            <Total label={t('payroll.net')} value={formatMoney(run.totalNet)} strong />
            <Total label={t('payroll.employer')} value={formatMoney(run.totalEmployerContributions)} />
          </div>
        )}
        <div className="flex flex-wrap gap-2">
          {!run && manage && period.status === 'OPEN' && <Button onClick={() => create.mutate(undefined)}><Plus /> {t('payroll.startRun')}</Button>}
          {run && (run.status === 'DRAFT' || run.status === 'CALCULATED') && manage && (
            <Button disabled={calculate.isPending} onClick={async () => setWarnings((await calculate.mutateAsync(run.id)).warnings)}>
              <Calculator /> {run.status === 'DRAFT' ? t('payroll.calculate') : t('payroll.recalculate')}
            </Button>
          )}
          {run?.status === 'CALCULATED' && approver && (
            <Button variant="default" disabled={approve.isPending || run.calculatedByMe} title={run.calculatedByMe ? t('payroll.otherApprover') : undefined}
                    onClick={() => approve.mutate(run.id)}><CheckCircle2 /> {t('payroll.approve')}</Button>
          )}
          {run?.status === 'APPROVED' && approver && <Button onClick={() => setPaying(run)}><Banknote /> {t('payroll.pay')}</Button>}
          {run?.status === 'APPROVED' && approver && <Button variant="ghost" onClick={() => reopen.mutate(run.id)}><Undo2 /> {t('payroll.sendBack')}</Button>}
          {run && (run.status === 'DRAFT' || run.status === 'CALCULATED') && manage && (
            <Button variant="ghost" onClick={() => { if (window.confirm(t('payroll.cancelConfirm'))) cancel.mutate(run.id) }}><XCircle /> {t('payroll.cancel')}</Button>
          )}
        </div>
        {run?.status === 'CALCULATED' && run.calculatedByMe && approver && <p className="text-sm text-muted-foreground">{t('payroll.otherApprover')}</p>}
        {run?.status === 'PAID' && <p className="text-sm">{t('payroll.paidOn', { date: formatDate(run.paymentDate), reference: run.paymentReference ?? '—' })}</p>}
        {warnings.length > 0 && (
          <ul className="grid gap-1 rounded-md bg-amber-50 p-3 text-sm text-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
            {warnings.map((w) => <li key={w}>{w}</li>)}
          </ul>
        )}
      </div>
      {run && run.status !== 'DRAFT' && <RunRecords run={run} />}
      {paying && <PayDialog run={paying} onClose={() => setPaying(null)} />}
    </section>
  )
}

function Total({ label, value, strong }: { label: string; value: string; strong?: boolean }) {
  return (
    <div className="rounded-lg border p-2">
      <div className="text-xs text-muted-foreground">{label}</div>
      <div className={`tabular-nums ${strong ? 'text-base font-semibold' : 'font-medium'}`}>{value}</div>
    </div>
  )
}

function PayDialog({ run, onClose }: { run: RunSummary; onClose: () => void }) {
  const { t } = useTranslation()
  const [date, setDate] = useState(new Date().toLocaleDateString('en-CA'))
  const [reference, setReference] = useState('')
  const pay = usePayrollMutation(() => payrollApi.pay(run.id, { paymentDate: date, reference: reference.trim() || undefined }), 'payroll.paid')
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('payroll.payTitle', { period: run.periodName })}
                description={t('payroll.payHint', { amount: formatMoney(run.totalNet), count: run.employees })} submitLabel={t('payroll.pay')}
                pending={pay.isPending} error={pay.isError ? problemMessage(pay.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!date) return; await pay.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="pyDate" label={t('payroll.paymentDate')}><Input id="pyDate" type="date" value={date} onChange={(e) => setDate(e.target.value)} /></FormField>
        <FormField id="pyRef" label={t('payroll.reference')}><Input id="pyRef" value={reference} placeholder="EFT-0001" onChange={(e) => setReference(e.target.value)} /></FormField>
      </div>
    </FormDialog>
  )
}

function RunRecords({ run }: { run: RunSummary }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const records = usePayrollQuery(['records', run.id, run.status, run.calculatedAt], () => payrollApi.records(run.id))
  const statutory = usePayrollQuery(['statutory', run.id, run.status, run.calculatedAt], () => payrollApi.statutory(run.id))
  const [busy, setBusy] = useState(false)
  const download = async (kind: 'payslips' | 'bank' | 'statutory' | string) => {
    setBusy(true)
    try {
      if (kind === 'payslips') openPdf(await payrollApi.payslips(run.id), `payslips-${run.periodName}.pdf`)
      else if (kind === 'bank') saveFile(await payrollApi.bankFile(run.id), `bank-payments-${run.periodName}.csv`)
      else if (kind === 'statutory') saveFile(await payrollApi.statutoryCsv(run.id), `statutory-${run.periodName}.csv`)
      else openPdf(await payrollApi.payslip(kind), 'payslip.pdf')
    } catch (error) {
      toast.error(problemMessage(error, t('common.failed')))
    } finally {
      setBusy(false)
    }
  }
  const approved = run.status === 'APPROVED' || run.status === 'PAID'
  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap justify-end gap-2">
        <Button size="sm" variant="outline" disabled={busy} onClick={() => download('payslips')}><FileDown /> {t('payroll.allPayslips')}</Button>
        {approved && (can(Permissions.PAYROLL_APPROVE) || can(Permissions.PAYROLL_MANAGE)) && (
          <Button size="sm" variant="outline" disabled={busy} onClick={() => download('bank')}><FileSpreadsheet /> {t('payroll.bankFile')}</Button>
        )}
        <Button size="sm" variant="outline" disabled={busy} onClick={() => download('statutory')}><FileSpreadsheet /> {t('payroll.statutoryCsv')}</Button>
      </div>
      <SimpleTable rows={records.data} loading={records.isLoading} rowKey={(r) => r.id} empty={t('payroll.noRecords')}
        columns={[
          { key: 'e', header: t('students.fields.name'), cell: (r) => (
            <span className="font-medium">{r.employeeName}
              <span className="block text-xs font-normal text-muted-foreground">{r.employeeNumber}{r.bankAccountNumber ? '' : ` · ${t('payroll.noAccount')}`}</span>
              {Number(r.unpaidLeaveDays) > 0 && <Badge variant="outline">{t('payroll.unpaidDays', { count: Number(r.unpaidLeaveDays) })}</Badge>}
            </span>
          ) },
          { key: 'g', header: t('payroll.gross'), className: 'text-right tabular-nums', cell: (r) => formatMoney(r.grossSalary) },
          { key: 'p', header: 'PAYE', className: 'hidden text-right tabular-nums md:table-cell', cell: (r) => formatMoney(r.items.find((i) => i.code === 'PAYE')?.amount ?? 0) },
          { key: 'd', header: t('payroll.deductions'), className: 'text-right tabular-nums', cell: (r) => formatMoney(r.totalDeductions) },
          { key: 'n', header: t('payroll.net'), className: 'text-right font-semibold tabular-nums', cell: (r) => formatMoney(r.netSalary) },
          { key: 'a', header: '', className: 'text-right', cell: (r) => <Button size="icon" variant="ghost" aria-label={t('payroll.payslip')} disabled={busy} onClick={() => download(r.id)}><FileDown /></Button> },
        ]} />
      {statutory.data && statutory.data.lines.length > 0 && (
        <section className="grid gap-2">
          <h4 className="font-medium">{t('payroll.statutory')}</h4>
          <SimpleTable rows={statutory.data.lines} rowKey={(l) => l.code} empty=""
            columns={[
              { key: 'n', header: t('payroll.component'), cell: (l) => <span className="font-medium">{l.name}</span> },
              { key: 't', header: t('payroll.kind'), cell: (l) => t(`payroll.type.${l.type}`) },
              { key: 'e', header: t('payroll.employees'), className: 'text-right', cell: (l) => l.employees },
              { key: 'a', header: t('payroll.total'), className: 'text-right font-semibold tabular-nums', cell: (l) => formatMoney(l.total) },
            ]} />
        </section>
      )}
    </div>
  )
}
