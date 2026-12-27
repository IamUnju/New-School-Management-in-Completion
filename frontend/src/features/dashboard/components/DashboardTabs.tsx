import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Tabs } from '@/components/ui/tabs'
import { Permissions } from '@/core/permissions/permissions'
import { usePermissions } from '@/core/permissions/usePermissions'
import { useFinanceDashboard, useHrDashboard, useSchoolDashboard } from '../hooks/useDashboards'
import { DashboardError, DashboardSkeleton, FinanceDashboardPanel, HrDashboardPanel, SchoolDashboardPanel } from './DashboardPanels'

type Board = 'school' | 'finance' | 'hr'

/** The dashboards the signed-in user may see (by permission code), one tab each; only the open tab is fetched. */
export function DashboardTabs({ initial }: { initial?: Board }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const boards: Board[] = []
  if (can(Permissions.DASHBOARD_VIEW) || can(Permissions.REPORTS_VIEW)) boards.push('school')
  if (can(Permissions.FINANCE_VIEW)) boards.push('finance')
  if (can(Permissions.HR_VIEW)) boards.push('hr')
  const [chosen, setChosen] = useState<Board | undefined>(initial)
  const board = chosen && boards.includes(chosen) ? chosen : boards[0]
  const school = useSchoolDashboard(board === 'school')
  const finance = useFinanceDashboard(board === 'finance')
  const hr = useHrDashboard(board === 'hr')
  if (!board) return null
  const query = board === 'school' ? school : board === 'finance' ? finance : hr
  return (
    <div className="grid gap-4">
      {boards.length > 1 && (
        <Tabs className="justify-self-start" value={board} onChange={setChosen}
              items={boards.map((b) => ({ value: b, label: t(`dashboards.tabs.${b}`) }))} />
      )}
      {query.isPending && <DashboardSkeleton />}
      {query.isError && <DashboardError error={query.error} />}
      {board === 'school' && school.data && <SchoolDashboardPanel data={school.data} />}
      {board === 'finance' && finance.data && <FinanceDashboardPanel data={finance.data} />}
      {board === 'hr' && hr.data && <HrDashboardPanel data={hr.data} />}
    </div>
  )
}
