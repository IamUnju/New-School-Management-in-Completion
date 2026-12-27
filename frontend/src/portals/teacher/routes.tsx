import { lazy } from 'react'
import type { RouteObject } from 'react-router'
import { PermissionGuard } from '@/app/router/PermissionGuard'
import { Permissions } from '@/core/permissions/permissions'

const TeacherHomePage = lazy(() => import('./TeacherHomePage'))
const MyLeavePage = lazy(() => import('@/features/human-resources/pages/MyLeavePage'))

export const teacherRoutes: RouteObject[] = [
  {
    index: true,
    element: (
      <PermissionGuard anyOf={[Permissions.PORTAL_TEACHER]}>
        <TeacherHomePage />
      </PermissionGuard>
    ),
  },
  {
    path: 'leave',
    element: (
      <PermissionGuard anyOf={[Permissions.PORTAL_TEACHER]}>
        <MyLeavePage />
      </PermissionGuard>
    ),
  },
]
