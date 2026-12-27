import { lazy } from 'react'
import type { RouteObject } from 'react-router'
import { PermissionGuard } from '@/app/router/PermissionGuard'
import { Permissions } from '@/core/permissions/permissions'

const SchoolSetupPage = lazy(() => import('@/features/school/pages/SchoolSetupPage'))
const UsersPage = lazy(() => import('@/features/authentication/pages/UsersPage'))
const PlatformSchoolsPage = lazy(() => import('@/features/school/pages/PlatformSchoolsPage'))
const RegisterSchoolPage = lazy(() => import('@/features/school/pages/RegisterSchoolPage'))
const StudentsPage = lazy(() => import('@/features/students/pages/StudentsPage'))
const AdmitStudentPage = lazy(() => import('@/features/students/pages/AdmitStudentPage'))
const StudentProfilePage = lazy(() => import('@/features/students/pages/StudentProfilePage'))
const AttendancePage = lazy(() => import('@/features/students/pages/AttendancePage'))
const PromotionPage = lazy(() => import('@/features/students/pages/PromotionPage'))
const ImportStudentsPage = lazy(() => import('@/features/students/pages/ImportStudentsPage'))
const AcademicsPage = lazy(() => import('@/features/academics/pages/AcademicsPage'))
const TimetablePage = lazy(() => import('@/features/timetable/pages/TimetablePage'))
const StaffPage = lazy(() => import('@/features/human-resources/pages/StaffPage'))
const FinancePage = lazy(() => import('@/features/finance/pages/FinancePage'))
const ExaminationsPage = lazy(() => import('@/features/examinations/pages/ExaminationsPage'))
const PayrollPage = lazy(() => import('@/features/payroll/pages/PayrollPage'))
const MarksPage = lazy(() => import('@/features/examinations/pages/MarksPage'))
const MessagesPage = lazy(() => import('@/features/communications/pages/MessagesPage'))
const AccountingPage = lazy(() => import('@/features/accounting/pages/AccountingPage'))
const EventsPage = lazy(() => import('@/features/events/pages/EventsPage'))
const ApprovalsPage = lazy(() => import('@/features/approvals/pages/ApprovalsPage'))
const ReportsPage = lazy(() => import('@/features/reports/pages/ReportsPage'))

/** Anyone who can view the books, ask for money, approve spending or plan budgets. */
export const ACCOUNTING_ACCESS = [
  Permissions.ACCOUNTING_VIEW, Permissions.ACCOUNTING_EXPENSE_REQUEST, Permissions.ACCOUNTING_EXPENSE_APPROVE, Permissions.ACCOUNTING_BUDGET_MANAGE,
]

/** Admin portal routes, mounted under /admin inside AppLayout. */
export const adminRoutes: RouteObject[] = [
  {
    path: 'school',
    element: (
      <PermissionGuard anyOf={[Permissions.SCHOOL_MANAGE, Permissions.SCHOOL_VIEW, Permissions.ACADEMIC_STRUCTURE_VIEW]}>
        <SchoolSetupPage />
      </PermissionGuard>
    ),
  },
  {
    path: 'users',
    element: (
      <PermissionGuard anyOf={[Permissions.USER_VIEW, Permissions.USER_MANAGE, Permissions.ROLE_VIEW, Permissions.ROLE_MANAGE]}>
        <UsersPage />
      </PermissionGuard>
    ),
  },
  {
    path: 'students',
    element: <PermissionGuard anyOf={[Permissions.STUDENT_VIEW]}><StudentsPage /></PermissionGuard>,
  },
  {
    path: 'students/new',
    element: <PermissionGuard anyOf={[Permissions.STUDENT_ADMIT]}><AdmitStudentPage /></PermissionGuard>,
  },
  {
    path: 'students/import',
    element: <PermissionGuard anyOf={[Permissions.STUDENT_IMPORT]}><ImportStudentsPage /></PermissionGuard>,
  },
  {
    path: 'students/promotion',
    element: <PermissionGuard anyOf={[Permissions.STUDENT_PROMOTE]}><PromotionPage /></PermissionGuard>,
  },
  {
    path: 'students/:id',
    element: <PermissionGuard anyOf={[Permissions.STUDENT_VIEW]}><StudentProfilePage /></PermissionGuard>,
  },
  {
    path: 'academics',
    element: <PermissionGuard anyOf={[Permissions.ACADEMICS_VIEW]}><AcademicsPage /></PermissionGuard>,
  },
  {
    path: 'timetable',
    element: <PermissionGuard anyOf={[Permissions.TIMETABLE_VIEW]}><TimetablePage /></PermissionGuard>,
  },
  {
    path: 'hr',
    element: <PermissionGuard anyOf={[Permissions.HR_VIEW]}><StaffPage /></PermissionGuard>,
  },
  {
    path: 'finance',
    element: <PermissionGuard anyOf={[Permissions.FINANCE_VIEW]}><FinancePage /></PermissionGuard>,
  },
  {
    path: 'examinations',
    element: <PermissionGuard anyOf={[Permissions.EXAMINATION_VIEW]}><ExaminationsPage /></PermissionGuard>,
  },
  {
    path: 'payroll',
    element: <PermissionGuard anyOf={[Permissions.PAYROLL_VIEW]}><PayrollPage /></PermissionGuard>,
  },
  {
    path: 'marks',
    element: <PermissionGuard anyOf={[Permissions.MARKS_ENTER, Permissions.EXAMINATION_MANAGE]}><MarksPage /></PermissionGuard>,
  },
  {
    path: 'communications',
    element: <PermissionGuard anyOf={[Permissions.COMMUNICATIONS_SEND]}><MessagesPage /></PermissionGuard>,
  },
  {
    path: 'accounting',
    element: <PermissionGuard anyOf={ACCOUNTING_ACCESS}><AccountingPage /></PermissionGuard>,
  },
  {
    path: 'events',
    element: <PermissionGuard anyOf={[Permissions.EVENTS_VIEW]}><EventsPage /></PermissionGuard>,
  },
  {
    path: 'approvals',
    element: <ApprovalsPage />,
  },
  {
    path: 'attendance',
    element: (
      <PermissionGuard anyOf={[Permissions.ATTENDANCE_TAKE, Permissions.ATTENDANCE_VIEW]}><AttendancePage /></PermissionGuard>
    ),
  },
  {
    path: 'reports',
    element: <PermissionGuard anyOf={[Permissions.REPORTS_VIEW]}><ReportsPage /></PermissionGuard>,
  },
]

/** Platform (Super Administrator) routes, mounted under /platform. */
export const platformRoutes: RouteObject[] = [
  {
    path: 'schools',
    element: (
      <PermissionGuard anyOf={[Permissions.SYSTEM_ADMINISTRATION]}>
        <PlatformSchoolsPage />
      </PermissionGuard>
    ),
  },
  {
    path: 'schools/new',
    element: (
      <PermissionGuard anyOf={[Permissions.SYSTEM_ADMINISTRATION]}>
        <RegisterSchoolPage />
      </PermissionGuard>
    ),
  },
]
