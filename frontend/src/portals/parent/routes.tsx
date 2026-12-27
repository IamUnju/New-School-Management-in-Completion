import { lazy } from 'react'
import type { RouteObject } from 'react-router'

const PortalHomePage = lazy(() => import('@/features/portal/pages/PortalHomePage'))
const PortalResultsPage = lazy(() => import('@/features/portal/pages/PortalResultsPage'))
const PortalFeesPage = lazy(() => import('@/features/portal/pages/PortalFeesPage'))
const PortalEventsPage = lazy(() => import('@/features/portal/pages/PortalEventsPage'))
const PortalTimetablePage = lazy(() => import('@/features/portal/pages/PortalTimetablePage'))
const PortalAssignmentsPage = lazy(() => import('@/features/portal/pages/PortalAssignmentsPage'))

/** Parent portal routes, mounted under /parent inside ParentLayout (guarded at the layout level). */
export const parentRoutes: RouteObject[] = [
  { index: true, element: <PortalHomePage portal="parent" /> },
  { path: 'results', element: <PortalResultsPage /> },
  { path: 'fees', element: <PortalFeesPage canPay /> },
  { path: 'events', element: <PortalEventsPage /> },
  { path: 'timetable', element: <PortalTimetablePage /> },
  { path: 'assignments', element: <PortalAssignmentsPage /> },
]
