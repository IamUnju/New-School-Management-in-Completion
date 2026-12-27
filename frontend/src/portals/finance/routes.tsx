import { lazy } from 'react'
import type { RouteObject } from 'react-router'
import { PermissionGuard } from '@/app/router/PermissionGuard'
import { Permissions } from '@/core/permissions/permissions'

const FinanceHomePage = lazy(() => import('./FinanceHomePage'))

export const financeRoutes: RouteObject[] = [
  {
    index: true,
    element: (
      <PermissionGuard anyOf={[Permissions.PORTAL_FINANCE]}>
        <FinanceHomePage />
      </PermissionGuard>
    ),
  },
]
