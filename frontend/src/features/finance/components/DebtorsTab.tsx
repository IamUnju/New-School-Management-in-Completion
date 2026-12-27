import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { useClasses } from '@/features/school/hooks/useSchoolQueries'
import { useDefaultYearId } from '@/features/students/hooks/useDefaultYearId'
import { useDebtors } from '../hooks/useFinanceQueries'
import { Money, Pager, SummaryCard } from './FinanceUi'

export function DebtorsTab() {
  const { t } = useTranslation()
  const yearId = useDefaultYearId()
  const classes = useClasses(yearId)
  const [classId, setClassId] = useState('')
  const [minBalance, setMinBalance] = useState('')
  const [overdue, setOverdue] = useState('')
  const [page, setPage] = useState(0)
  const report = useDebtors({ classId: classId || undefined, minBalance: minBalance ? Number(minBalance) : undefined,
    minDaysOverdue: overdue ? Number(overdue) : undefined, page, size: 20 })
  const s = report.data?.summary
  return (
    <div className="grid gap-4">
      <div className="grid grid-cols-2 gap-3 md:grid-cols-3 lg:grid-cols-6">
        <SummaryCard label={t('finance.debtors.total', { count: s?.students ?? 0 })} tone="danger"><Money value={s?.totalOutstanding} /></SummaryCard>
        <SummaryCard label={t('finance.ageing.notDue')}><Money value={s?.ageing.notDue} /></SummaryCard>
        <SummaryCard label={t('finance.ageing.days1To30')}><Money value={s?.ageing.days1To30} /></SummaryCard>
        <SummaryCard label={t('finance.ageing.days31To60')}><Money value={s?.ageing.days31To60} /></SummaryCard>
        <SummaryCard label={t('finance.ageing.days61To90')}><Money value={s?.ageing.days61To90} /></SummaryCard>
        <SummaryCard label={t('finance.ageing.over90')} tone="danger"><Money value={s?.ageing.over90} /></SummaryCard>
      </div>
      <div className="flex flex-wrap items-end gap-2">
        <Select aria-label={t('finance.class')} className="w-44" value={classId} onChange={(e) => { setClassId(e.target.value); setPage(0) }}>
          <option value="">{t('finance.allClasses')}</option>
          {classes.data?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </Select>
        <Input aria-label={t('finance.debtors.minBalance')} placeholder={t('finance.debtors.minBalance')} type="number" min="0" className="w-44"
               value={minBalance} onChange={(e) => { setMinBalance(e.target.value); setPage(0) }} />
        <Select aria-label={t('finance.debtors.overdue')} className="w-48" value={overdue} onChange={(e) => { setOverdue(e.target.value); setPage(0) }}>
          <option value="">{t('finance.debtors.anyAge')}</option>
          {[1, 31, 61, 91].map((d) => <option key={d} value={d}>{t('finance.debtors.overdueAtLeast', { days: d })}</option>)}
        </Select>
      </div>
      <SimpleTable rows={report.data?.debtors.content} loading={report.isLoading} rowKey={(d) => d.studentId} empty={t('finance.debtors.empty')}
        columns={[
          { key: 'st', header: t('finance.student'), cell: (d) => (
            <Link className="font-medium text-primary hover:underline" to={`/admin/students/${d.studentId}?tab=fees`}>{d.studentName}
              <span className="block text-xs font-normal text-muted-foreground">{d.admissionNumber}{d.className ? ` · ${d.className}` : ''}</span></Link>
          ) },
          { key: 'c', header: t('finance.debtors.contact'), className: 'hidden md:table-cell', cell: (d) => (d.contactPhone ? <span>{d.contactName}<span className="block text-xs text-muted-foreground">{d.contactPhone}</span></span> : '—') },
          { key: 'days', header: t('finance.debtors.daysOverdue'), className: 'text-right', cell: (d) => (d.daysOverdue > 0 ? d.daysOverdue : t('finance.ageing.notDue')) },
          { key: 'b30', header: t('finance.ageing.days1To30'), className: 'hidden lg:table-cell text-right', cell: (d) => <Money value={d.ageing.days1To30} /> },
          { key: 'b60', header: t('finance.ageing.days31To60'), className: 'hidden lg:table-cell text-right', cell: (d) => <Money value={d.ageing.days31To60} /> },
          { key: 'b90', header: t('finance.ageing.over60'), className: 'hidden lg:table-cell text-right', cell: (d) => <Money value={Number(d.ageing.days61To90) + Number(d.ageing.over90)} /> },
          { key: 'bal', header: t('finance.balance'), className: 'text-right', cell: (d) => <Money className="font-semibold" value={d.balance} /> },
        ]} />
      {report.data && <Pager page={page} totalPages={report.data.debtors.totalPages} total={report.data.debtors.totalElements} onChange={setPage} />}
    </div>
  )
}
