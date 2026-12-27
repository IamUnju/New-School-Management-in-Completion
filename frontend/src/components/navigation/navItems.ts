import type { LucideIcon } from 'lucide-react'
import {
  Award, BookOpen, CalendarClock, BookOpenCheck, CheckCheck, Building2, CalendarCheck, Globe2, CalendarDays, ClipboardCheck, Clock, FileBarChart, GraduationCap, HandCoins,
  LayoutDashboard, Landmark, Megaphone, PenLine, ScrollText, ShieldCheck, Users, Wallet,
} from 'lucide-react'
import { Permissions } from '@/core/permissions/permissions'

export interface NavItem {
  /** Translation key under "nav." */
  key: string
  to: string
  icon: LucideIcon
  /** Visible when the user holds ANY of these permission codes. */
  anyOf: string[]
}

export interface NavSection {
  key: string
  items: NavItem[]
}

/** The sidebar is built from this list filtered by the user's permissions (never by role names). */
export const navSections: NavSection[] = [
  {
    key: 'overview',
    items: [{ key: 'dashboard', to: '/', icon: LayoutDashboard, anyOf: [Permissions.DASHBOARD_VIEW] }],
  },
  {
    key: 'platform',
    items: [{ key: 'schools', to: '/platform/schools', icon: Globe2, anyOf: [Permissions.SYSTEM_ADMINISTRATION] }],
  },
  {
    key: 'portals',
    items: [
      { key: 'teacherPortal', to: '/teacher', icon: ClipboardCheck, anyOf: [Permissions.PORTAL_TEACHER] },
      { key: 'myLeave', to: '/teacher/leave', icon: CalendarDays, anyOf: [Permissions.PORTAL_TEACHER] },
      { key: 'parentPortal', to: '/parent', icon: Users, anyOf: [Permissions.PORTAL_PARENT] },
      { key: 'studentPortal', to: '/student', icon: GraduationCap, anyOf: [Permissions.PORTAL_STUDENT] },
      { key: 'myAssignments', to: '/student/assignments', icon: BookOpenCheck, anyOf: [Permissions.PORTAL_STUDENT] },
      { key: 'myResults', to: '/student/results', icon: Award, anyOf: [Permissions.PORTAL_STUDENT] },
      { key: 'myTimetable', to: '/student/timetable', icon: CalendarClock, anyOf: [Permissions.PORTAL_STUDENT] },
      { key: 'financePortal', to: '/finance', icon: HandCoins, anyOf: [Permissions.PORTAL_FINANCE] },
    ],
  },
  {
    key: 'school',
    items: [
      { key: 'school', to: '/admin/school', icon: Building2, anyOf: [Permissions.SCHOOL_MANAGE, Permissions.SCHOOL_VIEW, Permissions.ACADEMIC_STRUCTURE_VIEW] },
      { key: 'students', to: '/admin/students', icon: GraduationCap, anyOf: [Permissions.STUDENT_VIEW] },
      { key: 'attendance', to: '/admin/attendance', icon: CalendarCheck, anyOf: [Permissions.ATTENDANCE_TAKE, Permissions.ATTENDANCE_VIEW] },
      { key: 'academics', to: '/admin/academics', icon: BookOpen, anyOf: [Permissions.ACADEMICS_VIEW] },
      { key: 'timetable', to: '/admin/timetable', icon: Clock, anyOf: [Permissions.TIMETABLE_VIEW] },
      { key: 'examinations', to: '/admin/examinations', icon: ScrollText, anyOf: [Permissions.EXAMINATION_VIEW] },
      { key: 'marks', to: '/admin/marks', icon: PenLine, anyOf: [Permissions.MARKS_ENTER, Permissions.EXAMINATION_MANAGE] },
      { key: 'events', to: '/admin/events', icon: CalendarDays, anyOf: [Permissions.EVENTS_VIEW] },
    ],
  },
  {
    key: 'money',
    items: [
      { key: 'finance', to: '/admin/finance', icon: Wallet, anyOf: [Permissions.FINANCE_VIEW] },
      {
        key: 'accounting', to: '/admin/accounting', icon: Landmark,
        anyOf: [Permissions.ACCOUNTING_VIEW, Permissions.ACCOUNTING_EXPENSE_REQUEST, Permissions.ACCOUNTING_EXPENSE_APPROVE, Permissions.ACCOUNTING_BUDGET_MANAGE],
      },
    ],
  },
  {
    key: 'people',
    items: [
      { key: 'humanResources', to: '/admin/hr', icon: Users, anyOf: [Permissions.HR_VIEW] },
      { key: 'payroll', to: '/admin/payroll', icon: HandCoins, anyOf: [Permissions.PAYROLL_VIEW] },
    ],
  },
  {
    key: 'system',
    items: [
      { key: 'approvals', to: '/admin/approvals', icon: CheckCheck, anyOf: [] },
      { key: 'communications', to: '/admin/communications', icon: Megaphone, anyOf: [Permissions.COMMUNICATIONS_SEND] },
      { key: 'reports', to: '/admin/reports', icon: FileBarChart, anyOf: [Permissions.REPORTS_VIEW] },
      { key: 'users', to: '/admin/users', icon: ShieldCheck, anyOf: [Permissions.USER_VIEW, Permissions.USER_MANAGE, Permissions.ROLE_VIEW, Permissions.ROLE_MANAGE] },
    ],
  },
]
