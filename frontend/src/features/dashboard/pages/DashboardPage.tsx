import { useTranslation } from 'react-i18next'
import { PageHeader } from '@/components/forms/PageHeader'
import { useAuthStore } from '@/core/auth/authStore'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { DashboardTabs } from '../components/DashboardTabs'
import { SystemStatusCard } from '../components/SystemStatusCard'

/** Administrator / head teacher home: the school, fees and staff dashboards the user may see. */
export default function DashboardPage() {
  const { t } = useTranslation()
  const user = useAuthStore((state) => state.user)
  useDocumentTitle(t('nav.dashboard'))
  return (
    <div className="grid gap-6">
      <PageHeader title={t('dashboard.greeting', { name: user?.displayName ?? '' })} description={t('dashboard.intro')} />
      <DashboardTabs />
      <div className="grid gap-4 md:grid-cols-2">
        <SystemStatusCard />
      </div>
    </div>
  )
}
