import { useTranslation } from 'react-i18next'
import { Badge } from '@/components/ui/badge'
import { formatMoney } from '@/core/utils/format'
import { cn } from '@/core/utils/cn'
import type { Amount, ExpenseRequestStatus, FinancialReport } from '../types'

export function money(value: Amount | null | undefined, currency?: string) {
  return value === null || value === undefined || value === '' ? '' : formatMoney(value, currency)
}

/** Negative amounts in brackets, as accountants write them. */
export function signedMoney(value: Amount | null | undefined, currency?: string) {
  if (value === null || value === undefined || value === '') return ''
  const n = Number(value)
  return n < 0 ? `(${formatMoney(-n, currency)})` : formatMoney(n, currency)
}

const REQUEST_VARIANT: Record<ExpenseRequestStatus, 'secondary' | 'success' | 'destructive' | 'outline'> = {
  PENDING: 'secondary', APPROVED: 'success', REJECTED: 'destructive', CANCELLED: 'outline',
}

export function RequestStatusBadge({ status }: { status: ExpenseRequestStatus }) {
  const { t } = useTranslation()
  return <Badge variant={REQUEST_VARIANT[status]}>{t(`accounting.requestStatus.${status}`)}</Badge>
}

export function JournalStatusBadge({ status }: { status: string }) {
  const { t } = useTranslation()
  return <Badge variant={status === 'POSTED' ? 'success' : status === 'REVERSED' ? 'outline' : 'secondary'}>{t(`accounting.journalStatus.${status}`)}</Badge>
}

export function SectionCard({ title, actions, children, className }: { title?: string; actions?: React.ReactNode; children: React.ReactNode; className?: string }) {
  return (
    <section className={cn('grid gap-3 rounded-2xl border border-border/70 bg-card p-4 shadow-[0_1px_3px_rgb(16_24_40/0.06)] sm:p-5', className)}>
      {(title || actions) && (
        <div className="flex flex-wrap items-center justify-between gap-2">
          {title && <h2 className="text-base font-semibold">{title}</h2>}
          {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
        </div>
      )}
      {children}
    </section>
  )
}

/** Renders any financial report (same shape as its PDF and Excel export). */
export function ReportView({ report }: { report: FinancialReport }) {
  const { t } = useTranslation()
  const cell = (value: Amount | null | undefined, kind: 'MONEY' | 'PERCENT') =>
    value === null || value === undefined ? '' : kind === 'PERCENT' ? `${Number(value)}%` : signedMoney(value, report.currency)
  return (
    <div className="grid gap-4">
      {report.summary.length > 0 && (
        <div className="grid grid-cols-1 gap-3 min-[420px]:grid-cols-2 lg:grid-cols-3">
          {report.summary.map((f, i) => (
            <div key={f.label} className={cn('rounded-xl border p-3', i === report.summary.length - 1 && report.summary.length < 4
              ? 'border-transparent bg-primary text-primary-foreground' : 'bg-muted/40')}>
              <p className={cn('text-xs uppercase tracking-wide', i === report.summary.length - 1 && report.summary.length < 4 ? 'text-primary-foreground/85' : 'text-muted-foreground')}>{f.label}</p>
              <p className="text-lg font-bold tabular-nums">{f.label.endsWith('(%)') ? `${Number(f.value ?? 0)}%` : signedMoney(f.value, report.currency)}</p>
            </div>
          ))}
        </div>
      )}
      <div className="min-w-0 overflow-x-auto rounded-xl border">
        <table className="w-full text-sm">
          <thead className="bg-chrome text-left text-white">
            <tr>
              <th className="px-3 py-2 font-medium">{t('accounting.account')}</th>
              {report.columns.map((c) => <th key={c.label} className="whitespace-nowrap px-3 py-2 text-right font-medium">{c.label}</th>)}
            </tr>
          </thead>
          <tbody>
            {report.sections.map((s) => (
              <SectionRows key={s.heading} section={s} columns={report.columns} cell={cell} />
            ))}
          </tbody>
        </table>
      </div>
    </div>
  )
}

function SectionRows({ section, columns, cell }: {
  section: FinancialReport['sections'][number]
  columns: FinancialReport['columns']
  cell: (value: Amount | null | undefined, kind: 'MONEY' | 'PERCENT') => string
}) {
  const { t } = useTranslation()
  return (
    <>
      <tr className="bg-primary-soft">
        <td colSpan={columns.length + 1} className="px-3 py-2 font-semibold text-primary-strong">{section.heading}</td>
      </tr>
      {section.rows.length === 0 && (
        <tr><td colSpan={columns.length + 1} className="px-3 py-2 text-muted-foreground">{t('accounting.nothingInPeriod')}</td></tr>
      )}
      {section.rows.map((r, i) => (
        <tr key={`${r.label}-${i}`} className="border-b last:border-0">
          <td className="px-3 py-2">{r.label}</td>
          {columns.map((c, j) => <td key={c.label} className="whitespace-nowrap px-3 py-2 text-right tabular-nums">{cell(r.values[j], c.kind)}</td>)}
        </tr>
      ))}
      {section.total && (
        <tr className="border-y-2 font-semibold">
          <td className="px-3 py-2">{section.total.label}</td>
          {columns.map((c, j) => <td key={c.label} className="whitespace-nowrap px-3 py-2 text-right tabular-nums">{cell(section.total?.values[j], c.kind)}</td>)}
        </tr>
      )}
    </>
  )
}
