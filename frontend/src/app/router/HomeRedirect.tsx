import { lazy } from 'react'
import { Navigate } from 'react-router'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { ForbiddenPage } from './ErrorPages'

const DashboardPage = lazy(() => import('@/features/dashboard/pages/DashboardPage'))

/** "/" shows the dashboard, or sends portal-only users (parents, students, ...) to their portal. */
export function HomeRedirect() {
  const { can } = usePermissions()
  if (can(Permissions.DASHBOARD_VIEW)) return <DashboardPage />
  if (can(Permissions.PORTAL_PARENT)) return <Navigate to="/parent" replace />
  if (can(Permissions.PORTAL_TEACHER)) return <Navigate to="/teacher" replace />
  if (can(Permissions.PORTAL_STUDENT)) return <Navigate to="/student" replace />
  if (can(Permissions.PORTAL_FINANCE)) return <Navigate to="/finance" replace />
  return <ForbiddenPage />
}
