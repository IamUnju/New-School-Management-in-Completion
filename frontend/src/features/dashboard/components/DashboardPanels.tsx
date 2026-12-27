import { lazy, Suspense, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import {
  AlertTriangle, Banknote, BedDouble, CalendarCheck, CalendarDays, CalendarOff, ClipboardList, GraduationCap, HandCoins,
  Landmark, Receipt, TrendingUp, UserCheck, Users, Wallet,
} from 'lucide-react'
import { Skeleton } from '@/components/ui/skeleton'
import { StatCard, StatGrid } from '@/components/ui/stat-card'
import { problemMessage } from '@/core/api/axiosClient'
import { cn } from '@/core/utils/cn'
import { formatDate, formatDateTime, formatMoney } from '@/core/utils/format'
import type { Amount, FinanceDashboard, GradeCollection, HrDashboard, SchoolDashboard } from '../types'

const BarSeriesChart = lazy(() => import('@/components/charts/BarSeriesChart'))
const TrendLineChart = lazy(() => import('@/components/charts/TrendLineChart'))

const num = (v: Amount | null | undefined) => (v === null || v === undefined ? 0 : Number(v))
const pct = (v: Amount | null | undefined) => (v === null || v === undefined ? '—' : `${Number(v).toFixed(1)}%`)

/** Compact money for chart axes: 1.2M, 450K. */
function shortMoney(value: number) {
  if (Math.abs(value) >= 1_000_000) return `${(value / 1_000_000).toFixed(1)}M`
  if (Math.abs(value) >= 1_000) return `${Math.round(value / 1_000)}K`
  return String(value)
}

export function Panel({ title, children, className, action }: { title: string; children: ReactNode; className?: string; action?: ReactNode }) {
  return (
    <section className={cn('grid min-w-0 content-start gap-3 rounded-2xl border border-border/70 bg-card p-4 shadow-[0_1px_3px_rgb(16_24_40/0.06)] sm:p-5', className)}>
      <div className="flex items-center justify-between gap-2">
        <h2 className="font-semibold">{title}</h2>
        {action}
      </div>
      {children}
    </section>
  )
}

function ChartBox({ children, height = 240 }: { children: ReactNode; height?: number }) {
  return <Suspense fallback={<Skeleton className="w-full" style={{ height }} />}>{children}</Suspense>
}

export function DashboardSkeleton() {
  return (
    <div className="grid gap-4">
      <div className="grid grid-cols-1 gap-3 min-[420px]:grid-cols-2 xl:grid-cols-4">
        {Array.from({ length: 4 }, (_, i) => <Skeleton key={i} className="h-24 rounded-2xl" />)}
      </div>
      <Skeleton className="h-72 rounded-2xl" />
    </div>
  )
}

export function DashboardError({ error }: { error: unknown }) {
  const { t } = useTranslation()
  return <p className="rounded-xl border bg-card p-6 text-center text-sm text-muted-foreground">{problemMessage(error, t('common.failed'))}</p>
}

export function UpdatedAt({ at }: { at: string }) {
  const { t, i18n } = useTranslation()
  return <p className="text-xs text-muted-foreground">{t('dashboards.updatedAt', { time: formatDateTime(at, i18n.language) })}</p>
}

/** Collection rate per grade level: a bar per grade (percent paid) plus the table view of the same figures. */
export function FeesByGrade({ rows, currency }: { rows: GradeCollection[]; currency: string }) {
  const { t, i18n } = useTranslation()
  if (rows.length === 0) return <p className="text-sm text-muted-foreground">{t('dashboards.noBilling')}</p>
  return (
    <>
      <ChartBox>
        <BarSeriesChart horizontal yDomain={[0, 100]} valueFormatter={(v) => `${Math.round(v)}%`}
                        data={rows.map((r) => ({ label: r.gradeName, value: num(r.percentPaid) }))} />
      </ChartBox>
      <div className="overflow-x-auto">
        <table className="w-full text-sm">
          <thead className="text-xs text-muted-foreground">
            <tr>
              <th className="py-1 text-left font-medium">{t('dashboards.grade')}</th>
              <th className="py-1 text-right font-medium">{t('dashboards.students')}</th>
              <th className="py-1 text-right font-medium">{t('dashboards.billed')}</th>
              <th className="py-1 text-right font-medium">{t('dashboards.paid')}</th>
              <th className="py-1 text-right font-medium">%</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((r) => (
              <tr key={r.gradeName} className="border-t">
                <td className="py-1.5">{r.gradeName}</td>
                <td className="py-1.5 text-right tabular-nums">{r.students}</td>
                <td className="py-1.5 text-right tabular-nums">{formatMoney(r.billed, currency, i18n.language)}</td>
                <td className="py-1.5 text-right tabular-nums">{formatMoney(r.paid, currency, i18n.language)}</td>
                <td className="py-1.5 text-right tabular-nums">{pct(r.percentPaid)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  )
}

// ------------------------------------------------------------------ school

export function SchoolDashboardPanel({ data }: { data: SchoolDashboard }) {
  const { t, i18n } = useTranslation()
  const money = (v: Amount | null | undefined) => formatMoney(v, data.currencyCode, i18n.language)
  const today = data.attendanceToday
  const trend = data.attendanceTrend.filter((d) => d.rate !== null && d.rate !== undefined)
    .map((d) => ({ label: formatDate(d.date, i18n.language).replace(/,? \d{4}$/, ''), value: num(d.rate) }))
  const fees = data.termFees
  return (
    <div className="grid gap-4">
      <StatGrid>
        <StatCard icon={GraduationCap} highlight label={t('dashboards.activeStudents')} value={data.students.active}
                  hint={t('dashboards.genderSplit', { female: data.students.female, male: data.students.male })} />
        <StatCard icon={CalendarCheck} label={t('dashboards.attendanceToday')} value={pct(today.rate)}
                  hint={today.marked > 0 ? t('dashboards.absentToday', { count: today.absent }) : t('dashboards.notMarked')} />
        {fees ? (
          <StatCard icon={Wallet} label={t('dashboards.termCollection')} value={pct(fees.percentPaid)}
                    hint={t('dashboards.paidOf', { paid: money(fees.paid), billed: money(fees.billed) })} />
        ) : (
          <StatCard icon={BedDouble} label={t('dashboards.boarders')} value={data.students.boarders} />
        )}
        <StatCard icon={Users} label={t('dashboards.staff')} value={data.staff.active}
                  hint={t('dashboards.teachersOnLeave', { teachers: data.staff.teachers, leave: data.staff.onLeaveToday })} />
      </StatGrid>

      <div className="grid gap-4 xl:grid-cols-2">
        <Panel title={t('dashboards.attendanceTrend')}>
          {trend.length === 0 ? <p className="text-sm text-muted-foreground">{t('dashboards.noAttendance')}</p> : (
            <ChartBox><TrendLineChart data={trend} valueFormatter={(v) => `${Math.round(v)}%`} /></ChartBox>
          )}
        </Panel>
        <Panel title={t('dashboards.studentsByGrade')}>
          {data.students.byGrade.length === 0 ? <p className="text-sm text-muted-foreground">{t('dashboards.noStudents')}</p> : (
            <ChartBox><BarSeriesChart horizontal data={data.students.byGrade.map((r) => ({ label: r.label, value: r.count }))} /></ChartBox>
          )}
        </Panel>
        {fees && (
          <Panel title={t('dashboards.collectionByGrade', { term: data.termName ?? '' })}>
            <FeesByGrade rows={data.feesByGrade} currency={data.currencyCode} />
            <p className="text-sm text-muted-foreground">
              {t('dashboards.collectedTodayMonth', { today: money(data.collectedToday), month: money(data.collectedThisMonth) })}
            </p>
          </Panel>
        )}
        <Panel title={data.latestResults ? t('dashboards.latestResults', { exam: data.latestResults.examinationName }) : t('dashboards.results')}>
          {!data.latestResults ? <p className="text-sm text-muted-foreground">{t('dashboards.noResults')}</p> : (
            <>
              <p className="text-sm">{t('dashboards.schoolAverage', { average: pct(data.latestResults.average) })}</p>
              <ChartBox>
                <BarSeriesChart yDomain={[0, 100]} valueFormatter={(v) => `${Math.round(v)}%`}
                                data={data.latestResults.classes.map((c) => ({ label: c.className, value: num(c.average) }))} />
              </ChartBox>
            </>
          )}
        </Panel>
        <Panel title={t('dashboards.upcoming')}>
          {data.upcoming.length === 0 ? <p className="text-sm text-muted-foreground">{t('dashboards.noEvents')}</p> : (
            <ul className="grid gap-2">
              {data.upcoming.map((e) => (
                <li key={e.id} className="flex items-center gap-3 rounded-lg border p-2.5">
                  <CalendarDays className="size-4 shrink-0 text-primary-strong" />
                  <span className="min-w-0 flex-1">
                    <span className="block truncate text-sm font-medium">{e.title}</span>
                    <span className="block truncate text-xs text-muted-foreground">{formatDateTime(e.start, i18n.language)}{e.location ? ` · ${e.location}` : ''}</span>
                  </span>
                </li>
              ))}
            </ul>
          )}
        </Panel>
      </div>
      <UpdatedAt at={data.generatedAt} />
    </div>
  )
}

// ------------------------------------------------------------------ accountant

export function FinanceDashboardPanel({ data }: { data: FinanceDashboard }) {
  const { t, i18n } = useTranslation()
  const money = (v: Amount | null | undefined) => formatMoney(v, data.currencyCode, i18n.language)
  const daily = data.dailyCollections.map((d) => ({ label: d.date.slice(8, 10) + '/' + d.date.slice(5, 7), value: num(d.amount) }))
  const ageing = data.ageing.map((b) => ({ label: t(`dashboards.ageing.${b.bucket}`), value: num(b.amount) }))
  return (
    <div className="grid gap-4">
      <StatGrid>
        <StatCard icon={HandCoins} highlight label={t('dashboards.collectedToday')} value={money(data.collectedToday)}
                  hint={t('dashboards.thisMonth', { amount: money(data.collectedThisMonth) })} />
        <StatCard icon={TrendingUp} label={t('dashboards.termCollection')} value={pct(data.termFees.percentPaid)}
                  hint={t('dashboards.paidOf', { paid: money(data.termFees.paid), billed: money(data.termFees.billed) })} />
        <StatCard icon={AlertTriangle} label={t('dashboards.outstanding')} value={money(data.outstanding)}
                  hint={t('dashboards.debtors', { count: data.debtors })} />
        <StatCard icon={Landmark} label={t('dashboards.cashPosition')} value={money(data.cash.total)}
                  hint={t('dashboards.expensesMonth', { amount: money(data.expensesThisMonth) })} />
      </StatGrid>
      <div className="grid gap-4 xl:grid-cols-2">
        <Panel title={t('dashboards.dailyCollections')} className="xl:col-span-2">
          <ChartBox><BarSeriesChart data={daily} valueFormatter={shortMoney} /></ChartBox>
        </Panel>
        <Panel title={t('dashboards.collectionByGrade', { term: data.termName ?? '' })}>
          <FeesByGrade rows={data.feesByGrade} currency={data.currencyCode} />
        </Panel>
        <Panel title={t('dashboards.debtorsAgeing')}>
          <ChartBox><BarSeriesChart data={ageing} valueFormatter={shortMoney} /></ChartBox>
          <ul className="grid gap-1 text-sm">
            {data.ageing.map((b) => (
              <li key={b.bucket} className="flex justify-between gap-2 border-t pt-1">
                <span>{t(`dashboards.ageing.${b.bucket}`)} <span className="text-xs text-muted-foreground">({t('dashboards.invoices', { count: b.invoices })})</span></span>
                <span className="tabular-nums">{money(b.amount)}</span>
              </li>
            ))}
          </ul>
        </Panel>
        <Panel title={t('dashboards.byMethod')}>
          {data.collectionsByMethod.length === 0 ? <p className="text-sm text-muted-foreground">{t('dashboards.noPayments')}</p> : (
            <ul className="grid gap-1 text-sm">
              {data.collectionsByMethod.map((m) => (
                <li key={m.label} className="flex justify-between gap-2 border-t pt-1">
                  <span>{m.label} <span className="text-xs text-muted-foreground">({t('dashboards.payments', { count: m.count })})</span></span>
                  <span className="tabular-nums">{money(m.amount)}</span>
                </li>
              ))}
            </ul>
          )}
        </Panel>
        <Panel title={t('dashboards.cashPosition')}>
          <ul className="grid gap-1 text-sm">
            {([['cash', Banknote], ['bank', Landmark], ['mobile', Receipt]] as const).map(([key, Icon]) => (
              <li key={key} className="flex items-center justify-between gap-2 border-t pt-1">
                <span className="flex items-center gap-2"><Icon className="size-4 text-muted-foreground" /> {t(`dashboards.cash.${key}`)}</span>
                <span className="tabular-nums">{money(data.cash[key])}</span>
              </li>
            ))}
          </ul>
        </Panel>
      </div>
      <UpdatedAt at={data.generatedAt} />
    </div>
  )
}

// ------------------------------------------------------------------ HR

export function HrDashboardPanel({ data }: { data: HrDashboard }) {
  const { t, i18n } = useTranslation()
  const money = (v: Amount | null | undefined) => formatMoney(v, data.currencyCode, i18n.language)
  const a = data.attendanceToday
  const payroll = data.payroll.map((p) => ({ label: p.periodName.replace(/ \d{4}$/, (y) => ` ${y.slice(-2)}`), value: num(p.net) }))
  return (
    <div className="grid gap-4">
      <StatGrid>
        <StatCard icon={Users} highlight label={t('dashboards.totalStaff')} value={data.totalStaff}
                  hint={t('dashboards.teachingSplit', { teachers: data.teachers, others: data.nonTeaching })} />
        <StatCard icon={UserCheck} label={t('dashboards.staffPresent')} value={a.marked > 0 ? a.present + a.late : '—'}
                  hint={a.marked > 0 ? t('dashboards.staffAbsentLate', { absent: a.absent, late: a.late }) : t('dashboards.notMarked')} />
        <StatCard icon={CalendarOff} label={t('dashboards.onLeaveToday')} value={data.onLeaveToday} />
        <StatCard icon={ClipboardList} label={t('dashboards.pendingLeave')} value={data.pendingLeaveRequests} />
      </StatGrid>
      <div className="grid gap-4 xl:grid-cols-2">
        <Panel title={t('dashboards.byDepartment')}>
          {data.byDepartment.length === 0 ? <p className="text-sm text-muted-foreground">{t('dashboards.noStaff')}</p> : (
            <ChartBox><BarSeriesChart horizontal data={data.byDepartment.map((r) => ({ label: r.label === '—' ? t('dashboards.noDepartment') : r.label, value: r.count }))} /></ChartBox>
          )}
        </Panel>
        {data.payroll.length > 0 && (
          <Panel title={t('dashboards.netPayroll')}>
            <ChartBox><BarSeriesChart data={payroll} valueFormatter={shortMoney} /></ChartBox>
            <ul className="grid gap-1 text-sm">
              {[...data.payroll].reverse().slice(0, 3).map((p) => (
                <li key={p.periodName} className="flex justify-between gap-2 border-t pt-1">
                  <span>{p.periodName} <span className="text-xs text-muted-foreground">({t(`payroll.status.${p.status}`, p.status)})</span></span>
                  <span className="tabular-nums">{money(p.gross)} → {money(p.net)}</span>
                </li>
              ))}
            </ul>
          </Panel>
        )}
        <Panel title={t('dashboards.contractsEnding')}>
          {data.contractsEnding.length === 0 ? <p className="text-sm text-muted-foreground">{t('dashboards.noContractsEnding')}</p> : (
            <ul className="grid gap-1 text-sm">
              {data.contractsEnding.map((c) => (
                <li key={c.employeeId + c.endDate} className="flex justify-between gap-2 border-t pt-1">
                  <span>{c.employeeName} <span className="text-xs text-muted-foreground">({c.contractType})</span></span>
                  <span>{formatDate(c.endDate, i18n.language)}</span>
                </li>
              ))}
            </ul>
          )}
        </Panel>
        <Panel title={t('dashboards.byStatus')}>
          <ul className="grid gap-1 text-sm">
            {data.byStatus.map((r) => (
              <li key={r.label} className="flex justify-between gap-2 border-t pt-1">
                <span>{t(`hr.status.${r.label}`, r.label)}</span><span className="tabular-nums">{r.count}</span>
              </li>
            ))}
          </ul>
        </Panel>
      </div>
      <UpdatedAt at={data.generatedAt} />
    </div>
  )
}
