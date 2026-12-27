import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { FileDown, FileSpreadsheet } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { Skeleton } from '@/components/ui/skeleton'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { toast } from '@/core/hooks/useToast'
import { todayIso } from '@/core/utils/format'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { openPdf } from '@/features/finance/api/financeApi'
import { saveFile } from '@/features/human-resources/api/hrApi'
import { accountingApi, type ReportQuery } from '../api/accountingApi'
import type { ReportCode } from '../types'
import { ReportView, SectionCard } from './AccountingUi'

const CODES: ReportCode[] = ['INCOME_STATEMENT', 'BALANCE_SHEET', 'CASH_FLOW', 'TRIAL_BALANCE', 'EXPENSES', 'REVENUE', 'BUDGET_VS_ACTUAL']
const POINT_IN_TIME: ReportCode[] = ['BALANCE_SHEET', 'TRIAL_BALANCE']

/** Financial reports from posted journals, with PDF and Excel export. */
export function ReportsPanel() {
  const { t } = useTranslation()
  const school = useSchoolKey()
  const today = todayIso()
  const [code, setCode] = useState<ReportCode>('INCOME_STATEMENT')
  const [from, setFrom] = useState(`${today.slice(0, 4)}-01-01`)
  const [to, setTo] = useState(today)
  const [budgetId, setBudgetId] = useState('')
  const budgets = useQuery({ queryKey: ['accounting', school, 'budgets'], queryFn: accountingApi.budgets, enabled: school !== 'none' && code === 'BUDGET_VS_ACTUAL' })
  const query: ReportQuery = { code, from: POINT_IN_TIME.includes(code) || code === 'BUDGET_VS_ACTUAL' ? undefined : from, to: code === 'BUDGET_VS_ACTUAL' ? undefined : to, budgetId: code === 'BUDGET_VS_ACTUAL' ? budgetId : undefined }
  const ready = code !== 'BUDGET_VS_ACTUAL' || Boolean(budgetId)
  const report = useQuery({ queryKey: ['accounting', school, 'report', query], queryFn: () => accountingApi.report(query), enabled: school !== 'none' && ready })
  const [exporting, setExporting] = useState(false)
  const download = async (format: 'pdf' | 'xlsx') => {
    setExporting(true)
    try {
      const blob = await accountingApi.exportReport(query, format)
      const name = `${code.toLowerCase().replaceAll('_', '-')}-${to}.${format}`
      if (format === 'pdf') openPdf(blob, name)
      else saveFile(blob, name)
    } catch (e) {
      toast.error(problemMessage(e, t('common.failed')))
    } finally {
      setExporting(false)
    }
  }
  return (
    <SectionCard title={t('accounting.reports.title')} actions={
      <>
        <Button variant="outline" size="sm" disabled={!ready || exporting} onClick={() => download('pdf')}><FileDown /> PDF</Button>
        <Button variant="outline" size="sm" disabled={!ready || exporting} onClick={() => download('xlsx')}><FileSpreadsheet /> Excel</Button>
      </>
    }>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <FormField id="rpCode" label={t('accounting.reports.report')}>
          <Select id="rpCode" value={code} onChange={(e) => setCode(e.target.value as ReportCode)}>
            {CODES.map((c) => <option key={c} value={c}>{t(`accounting.reports.codes.${c}`)}</option>)}
          </Select>
        </FormField>
        {code === 'BUDGET_VS_ACTUAL' ? (
          <FormField id="rpBudget" label={t('accounting.budgets.budget')}>
            <Select id="rpBudget" value={budgetId} onChange={(e) => setBudgetId(e.target.value)}>
              <option value="">{t('common.choose')}</option>
              {budgets.data?.map((b) => <option key={b.id} value={b.id}>{b.name} · {b.academicYearName}</option>)}
            </Select>
          </FormField>
        ) : (
          <>
            {!POINT_IN_TIME.includes(code) && (
              <FormField id="rpFrom" label={t('accounting.from')}><Input id="rpFrom" type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></FormField>
            )}
            <FormField id="rpTo" label={POINT_IN_TIME.includes(code) ? t('accounting.asAt') : t('accounting.to')}>
              <Input id="rpTo" type="date" value={to} onChange={(e) => setTo(e.target.value)} />
            </FormField>
          </>
        )}
      </div>
      <p className="text-sm text-muted-foreground">{t(`accounting.reports.hints.${code}`)}</p>
      {!ready ? null : report.isLoading ? <Skeleton className="h-64" /> : report.isError
        ? <p className="text-sm text-destructive">{problemMessage(report.error, t('common.failed'))}</p>
        : report.data && <ReportView report={report.data} />}
    </SectionCard>
  )
}
