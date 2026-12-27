import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { FileText, HandCoins, TrendingDown } from 'lucide-react'
import { PageHeader } from '@/components/forms/PageHeader'
import { Button } from '@/components/ui/button'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { Permissions } from '@/core/permissions/permissions'
import { usePermissions } from '@/core/permissions/usePermissions'
import { DashboardError, DashboardSkeleton, FinanceDashboardPanel } from '@/features/dashboard/components/DashboardPanels'
import { useFinanceDashboard } from '@/features/dashboard/hooks/useDashboards'

/** The accountant's desk: today's collections, collection rate by grade, debtors ageing and cash, with shortcuts. */
export default function FinanceHomePage() {
  const { t } = useTranslation()
  useDocumentTitle(t('portals.finance.title'))
  const { can } = usePermissions()
  const dashboard = useFinanceDashboard(can(Permissions.FINANCE_VIEW))
  return (
    <div className="grid gap-6">
      <PageHeader
        title={t('portals.finance.title')}
        description={t('portals.finance.intro')}
        actions={can(Permissions.FINANCE_VIEW) && (
          <>
            <Button asChild><Link to="/admin/finance"><HandCoins /> {t('portals.finance.tiles.recordPayment')}</Link></Button>
            <Button asChild variant="secondary"><Link to="/admin/finance"><FileText /> {t('portals.finance.tiles.invoices')}</Link></Button>
            <Button asChild variant="secondary"><Link to="/admin/finance"><TrendingDown /> {t('portals.finance.tiles.debtors')}</Link></Button>
          </>
        )}
      />
      {dashboard.isPending && dashboard.fetchStatus !== 'idle' && <DashboardSkeleton />}
      {dashboard.isError && <DashboardError error={dashboard.error} />}
      {dashboard.data && <FinanceDashboardPanel data={dashboard.data} />}
    </div>
  )
}
