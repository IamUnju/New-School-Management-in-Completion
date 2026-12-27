import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { FileSpreadsheet } from 'lucide-react'
import { PageHeader } from '@/components/forms/PageHeader'
import { Button } from '@/components/ui/button'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { Permissions } from '@/core/permissions/permissions'
import { usePermissions } from '@/core/permissions/usePermissions'
import { DashboardTabs } from '@/features/dashboard/components/DashboardTabs'

/**
 * Cross-module reports: the school, fees and staff figures with their tables. Financial statements (income statement,
 * balance sheet, cash flow, budget vs actual) with PDF / Excel export live in Accounting → Reports.
 */
export default function ReportsPage() {
  const { t } = useTranslation()
  useDocumentTitle(t('nav.reports'))
  const { can } = usePermissions()
  return (
    <div className="grid gap-6">
      <PageHeader
        title={t('nav.reports')}
        description={t('reports.intro')}
        actions={can(Permissions.ACCOUNTING_VIEW) && (
          <Button asChild variant="secondary"><Link to="/admin/accounting"><FileSpreadsheet /> {t('reports.financialStatements')}</Link></Button>
        )}
      />
      <DashboardTabs />
    </div>
  )
}
