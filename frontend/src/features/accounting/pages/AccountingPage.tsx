import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Tabs } from '@/components/ui/tabs'
import { PageHeader } from '@/components/forms/PageHeader'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { BudgetsTab } from '../components/BudgetsTab'
import { ExpensesTab } from '../components/ExpensesTab'
import { IncomeTab } from '../components/IncomeTab'
import { JournalsTab } from '../components/JournalsTab'
import { LedgerTab } from '../components/LedgerTab'
import { OverviewTab } from '../components/OverviewTab'
import { ReportsPanel } from '../components/ReportsPanel'

type Tab = 'overview' | 'journals' | 'income' | 'expenses' | 'budgets' | 'reports' | 'ledger'

export default function AccountingPage() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  useDocumentTitle(t('nav.accounting'))
  const [params, setParams] = useSearchParams()
  const viewer = can(Permissions.ACCOUNTING_VIEW)
  const budgets = viewer || can(Permissions.ACCOUNTING_BUDGET_MANAGE)
  const tabs: Tab[] = [
    ...(viewer ? (['overview', 'journals', 'income'] as Tab[]) : []),
    'expenses',
    ...(budgets ? (['budgets'] as Tab[]) : []),
    ...(viewer || can(Permissions.REPORTS_VIEW) ? (['reports'] as Tab[]) : []),
    ...(viewer ? (['ledger'] as Tab[]) : []),
  ]
  const requested = params.get('tab') as Tab | null
  const tab: Tab = requested && tabs.includes(requested) ? requested : tabs[0]
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.accounting')} description={t('accounting.intro')} />
      <SchoolRequired>
        <Tabs items={tabs.map((v) => ({ value: v, label: t(`accounting.tabs.${v}`) }))} value={tab}
              onChange={(value) => setParams({ tab: value }, { replace: true })} />
        {tab === 'overview' && <OverviewTab />}
        {tab === 'journals' && <JournalsTab />}
        {tab === 'income' && <IncomeTab />}
        {tab === 'expenses' && <ExpensesTab />}
        {tab === 'budgets' && <BudgetsTab />}
        {tab === 'reports' && <ReportsPanel />}
        {tab === 'ledger' && <LedgerTab />}
      </SchoolRequired>
    </div>
  )
}
