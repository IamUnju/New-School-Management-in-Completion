import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Plus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { PageHeader } from '@/components/forms/PageHeader'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { formatDate } from '@/core/utils/format'
import { hrRecordsApi } from '../api/hrApi'
import { useHrMutation, useHrQuery } from '../hooks/useHrQueries'
import { LeaveBalanceTable } from '../components/EmployeeFileDialog'
import { LeaveRequestDialog, LeaveStatusBadge } from '../components/LeaveTab'

/** Any member of staff with a login: own leave balances, requests and new requests. */
export default function MyLeavePage() {
  const { t } = useTranslation()
  useDocumentTitle(t('nav.myLeave'))
  const thisYear = new Date().getFullYear()
  const [year, setYear] = useState(thisYear)
  const [requesting, setRequesting] = useState(false)
  const mine = useHrQuery(['myLeave', year], () => hrRecordsApi.myLeave(year))
  const cancel = useHrMutation((id: string) => hrRecordsApi.cancelLeave(id), 'hr.leave.cancelled')
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.myLeave')} description={t('hr.leave.myIntro')}
                  actions={mine.data && <Button onClick={() => setRequesting(true)}><Plus /> {t('hr.leave.request')}</Button>} />
      {mine.isError && <p className="rounded-xl border bg-card p-6 text-center text-sm text-muted-foreground">{problemMessage(mine.error, t('common.failed'))}</p>}
      <Select aria-label={t('hr.year')} className="w-28" value={String(year)} onChange={(e) => setYear(Number(e.target.value))}>
        {[thisYear - 1, thisYear, thisYear + 1].map((y) => <option key={y} value={y}>{y}</option>)}
      </Select>
      <LeaveBalanceTable rows={mine.data?.balances} loading={mine.isLoading} />
      <SimpleTable rows={mine.data?.requests} loading={mine.isLoading} rowKey={(r) => r.id} empty={t('hr.leave.none')}
        columns={[
          { key: 't', header: t('hr.leave.type'), cell: (r) => <span className="font-medium">{r.leaveTypeName}</span> },
          { key: 'd', header: t('hr.period'), cell: (r) => `${formatDate(r.startDate)} – ${formatDate(r.endDate)} (${t('hr.leave.days', { count: r.days })})` },
          { key: 's', header: t('students.fields.status'), cell: (r) => <span className="grid gap-0.5"><LeaveStatusBadge status={r.status} />{r.decisionNote && <span className="text-xs text-muted-foreground">{r.decisionNote}</span>}</span> },
          { key: 'a', header: '', className: 'text-right', cell: (r) => (r.status === 'PENDING' || (r.status === 'APPROVED' && r.startDate > new Date().toLocaleDateString('en-CA'))) && (
            <Button size="sm" variant="ghost" onClick={() => cancel.mutate(r.id)}>{t('hr.leave.cancel')}</Button>
          ) },
        ]} />
      {requesting && <LeaveRequestDialog onClose={() => setRequesting(false)} />}
    </div>
  )
}
