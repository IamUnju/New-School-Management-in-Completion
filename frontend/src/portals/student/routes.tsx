import { lazy, type ReactNode } from 'react'
import type { RouteObject } from 'react-router'
import { PermissionGuard } from '@/app/router/PermissionGuard'
import { Permissions } from '@/core/permissions/permissions'

const PortalHomePage = lazy(() => import('@/features/portal/pages/PortalHomePage'))
const PortalResultsPage = lazy(() => import('@/features/portal/pages/PortalResultsPage'))
const PortalTimetablePage = lazy(() => import('@/features/portal/pages/PortalTimetablePage'))
const PortalEventsPage = lazy(() => import('@/features/portal/pages/PortalEventsPage'))
const PortalFeesPage = lazy(() => import('@/features/portal/pages/PortalFeesPage'))
const MyAssignmentsPage = lazy(() => import('@/features/examinations/pages/MyAssignmentsPage'))

const student = (node: ReactNode) => <PermissionGuard anyOf={[Permissions.PORTAL_STUDENT]}>{node}</PermissionGuard>

/** Student portal routes, mounted under /student: own timetable, assignments (with online hand-in) and results. */
export const studentRoutes: RouteObject[] = [
  { index: true, element: student(<PortalHomePage portal="student" />) },
  { path: 'assignments', element: student(<MyAssignmentsPage />) },
  { path: 'results', element: student(<PortalResultsPage />) },
  { path: 'timetable', element: student(<PortalTimetablePage />) },
  { path: 'events', element: student(<PortalEventsPage />) },
  { path: 'fees', element: student(<PortalFeesPage canPay={false} />) },
]
