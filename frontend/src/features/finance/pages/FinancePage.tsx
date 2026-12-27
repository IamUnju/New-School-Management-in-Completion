import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Tabs } from '@/components/ui/tabs'
import { PageHeader } from '@/components/forms/PageHeader'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { DebtorsTab } from '../components/DebtorsTab'
import { FeeSetupTab } from '../components/FeeSetupTab'
import { InvoicesTab } from '../components/InvoicesTab'
import { PaymentsTab } from '../components/PaymentsTab'

type Tab = 'invoices' | 'payments' | 'debtors' | 'setup'

export default function FinancePage() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const [params, setParams] = useSearchParams()
  useDocumentTitle(t('nav.finance'))
  const tabs: Tab[] = ['invoices', ...(can(Permissions.FINANCE_PAYMENT_VIEW) ? ['payments' as const] : []), 'debtors', 'setup']
  const requested = params.get('tab') as Tab | null
  const tab: Tab = requested && tabs.includes(requested) ? requested : tabs[0]
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.finance')} description={t('finance.intro')} />
      <SchoolRequired>
        <Tabs items={tabs.map((value) => ({ value, label: t(`finance.tabs.${value}`) }))} value={tab}
              onChange={(value) => setParams({ tab: value }, { replace: true })} />
        {tab === 'invoices' && <InvoicesTab />}
        {tab === 'payments' && <PaymentsTab />}
        {tab === 'debtors' && <DebtorsTab />}
        {tab === 'setup' && <FeeSetupTab />}
      </SchoolRequired>
    </div>
  )
}
