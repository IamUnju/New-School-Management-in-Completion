import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Tabs } from '@/components/ui/tabs'
import { PageHeader } from '@/components/forms/PageHeader'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { RunsTab } from '../components/RunsTab'
import { SalariesTab } from '../components/SalariesTab'
import { SetupTab } from '../components/SetupTab'

type Tab = 'runs' | 'salaries' | 'setup'
const TABS: Tab[] = ['runs', 'salaries', 'setup']

export default function PayrollPage() {
  const { t } = useTranslation()
  useDocumentTitle(t('nav.payroll'))
  const [params, setParams] = useSearchParams()
  const requested = params.get('tab') as Tab | null
  const tab: Tab = requested && TABS.includes(requested) ? requested : 'runs'
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.payroll')} description={t('payroll.intro')} />
      <SchoolRequired>
        <Tabs items={TABS.map((v) => ({ value: v, label: t(`payroll.tabs.${v}`) }))} value={tab}
              onChange={(value) => setParams({ tab: value }, { replace: true })} />
        {tab === 'runs' && <RunsTab />}
        {tab === 'salaries' && <SalariesTab />}
        {tab === 'setup' && <SetupTab />}
      </SchoolRequired>
    </div>
  )
}
