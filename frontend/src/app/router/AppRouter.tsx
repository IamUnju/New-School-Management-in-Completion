import { lazy, Suspense, type ReactNode } from 'react'
import { createBrowserRouter, RouterProvider } from 'react-router'
import { AppLayout } from '@/layouts/AppLayout'
import { AuthLayout } from '@/layouts/AuthLayout'
import { ParentLayout } from '@/layouts/ParentLayout'
import { Skeleton } from '@/components/ui/skeleton'
import { Permissions } from '@/core/permissions/permissions'
import { adminRoutes, platformRoutes } from '@/portals/admin/routes'
import { teacherRoutes } from '@/portals/teacher/routes'
import { studentRoutes } from '@/portals/student/routes'
import { financeRoutes } from '@/portals/finance/routes'
import { parentRoutes } from '@/portals/parent/routes'
import { ProtectedRoute } from './ProtectedRoute'
import { PermissionGuard } from './PermissionGuard'
import { HomeRedirect } from './HomeRedirect'
import { NotFoundPage } from './ErrorPages'

const LoginPage = lazy(() => import('@/features/authentication/pages/LoginPage'))
const ForgotPasswordPage = lazy(() => import('@/features/authentication/pages/ForgotPasswordPage'))

function PageFallback() {
  return (
    <div className="grid gap-3 p-4">
      <Skeleton className="h-8 w-48" />
      <Skeleton className="h-32 w-full" />
    </div>
  )
}

const withSuspense = (node: ReactNode) => <Suspense fallback={<PageFallback />}>{node}</Suspense>

const router = createBrowserRouter([
  {
    element: <AuthLayout />,
    children: [
      { path: '/login', element: withSuspense(<LoginPage />) },
      { path: '/forgot-password', element: withSuspense(<ForgotPasswordPage />) },
    ],
  },
  {
    path: '/parent',
    element: (
      <ProtectedRoute>
        <PermissionGuard anyOf={[Permissions.PORTAL_PARENT]}>
          <ParentLayout />
        </PermissionGuard>
      </ProtectedRoute>
    ),
    children: parentRoutes.map((route) => ({ ...route, element: withSuspense(route.element) })),
  },
  {
    path: '/',
    element: (
      <ProtectedRoute>
        <AppLayout />
      </ProtectedRoute>
    ),
    children: [
      { index: true, element: withSuspense(<HomeRedirect />) },
      { path: 'admin', children: adminRoutes.map((r) => ({ ...r, element: withSuspense(r.element) })) },
      { path: 'platform', children: platformRoutes.map((r) => ({ ...r, element: withSuspense(r.element) })) },
      { path: 'teacher', children: teacherRoutes.map((r) => ({ ...r, element: withSuspense(r.element) })) },
      { path: 'student', children: studentRoutes.map((r) => ({ ...r, element: withSuspense(r.element) })) },
      { path: 'finance', children: financeRoutes.map((r) => ({ ...r, element: withSuspense(r.element) })) },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
])

export function AppRouter() {
  return <RouterProvider router={router} />
}
