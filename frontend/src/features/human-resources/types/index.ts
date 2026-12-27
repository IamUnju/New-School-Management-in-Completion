export type EmploymentStatus = 'ACTIVE' | 'ON_LEAVE' | 'SUSPENDED' | 'TERMINATED' | 'RETIRED'
export const EMPLOYMENT_STATUSES: EmploymentStatus[] = ['ACTIVE', 'ON_LEAVE', 'SUSPENDED', 'TERMINATED', 'RETIRED']

export interface Department {
  id: string
  name: string
}

export interface Position {
  id: string
  name: string
  departmentId?: string
  departmentName?: string
}

export interface TeacherProfile {
  registrationNumber?: string
  specialization?: string
  maxPeriodsPerWeek?: number
}

export interface Employee {
  id: string
  employeeNumber: string
  firstName: string
  middleName?: string
  lastName: string
  fullName: string
  gender?: 'MALE' | 'FEMALE'
  dateOfBirth?: string
  phone?: string
  email?: string
  departmentId?: string
  departmentName?: string
  positionId?: string
  positionName?: string
  employmentDate?: string
  status: EmploymentStatus
  hasLogin: boolean
  createdAt: string
  teacher?: TeacherProfile
  bankName?: string
  bankAccountNumber?: string
  tinNumber?: string
  nssfNumber?: string
}

export interface EmployeeInput {
  firstName: string
  middleName?: string
  lastName: string
  gender?: string
  dateOfBirth?: string
  phone?: string
  email?: string
  departmentId?: string
  positionId?: string
  employmentDate?: string
  teacher?: TeacherProfile
  bankName?: string
  bankAccountNumber?: string
  tinNumber?: string
  nssfNumber?: string
}

export interface EmployeeFilter {
  q?: string
  status?: EmploymentStatus
  departmentId?: string
  teachersOnly?: boolean
  page?: number
  size?: number
}

// ---------------------------------------------------------------- Phase 6

export type ContractType = 'PERMANENT' | 'CONTRACT' | 'PART_TIME' | 'PROBATION'
export const CONTRACT_TYPES: ContractType[] = ['PERMANENT', 'CONTRACT', 'PART_TIME', 'PROBATION']

export interface Contract {
  id: string
  type: ContractType
  startDate: string
  endDate?: string
  basicSalary: number | string
  status: 'ACTIVE' | 'ENDED' | 'TERMINATED'
  notes?: string
  expiresSoon: boolean
}

export interface Qualification {
  id: string
  name: string
  level?: string
  institution?: string
  completionYear?: number
}

export interface EmployeeDocument {
  id: string
  type: string
  fileName?: string
  uploadedAt: string
}

export type StaffAttendanceStatus = 'PRESENT' | 'ABSENT' | 'LATE' | 'ON_LEAVE'
export const STAFF_ATTENDANCE: StaffAttendanceStatus[] = ['PRESENT', 'LATE', 'ABSENT', 'ON_LEAVE']

export interface AttendanceRow {
  employeeId: string
  employeeNumber: string
  employeeName: string
  departmentName?: string
  status?: StaffAttendanceStatus
  checkIn?: string
  checkOut?: string
  remarks?: string
  onLeave: boolean
  recorded: boolean
}

export interface AttendanceRegister {
  date: string
  workingDay: boolean
  rows: AttendanceRow[]
  counts: Record<string, number>
}

export interface AttendanceSummary {
  from: string
  to: string
  workingDays: number
  rows: { employeeId: string; employeeNumber: string; employeeName: string; present: number; late: number; absent: number; onLeave: number; unrecorded: number }[]
}

export interface LeaveType {
  id: string
  name: string
  annualDays: number
  paid: boolean
  active: boolean
}

export type LeaveStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'

export interface LeaveRequest {
  id: string
  employeeId: string
  employeeNumber?: string
  employeeName?: string
  leaveTypeId: string
  leaveTypeName: string
  paid: boolean
  startDate: string
  endDate: string
  days: number
  reason?: string
  status: LeaveStatus
  requestedAt: string
  decidedAt?: string
  decisionNote?: string
  ownRequest: boolean
}

export interface LeaveBalance {
  leaveTypeId: string
  leaveTypeName: string
  paid: boolean
  entitlement: number
  taken: number
  pending: number
  remaining: number
}

export interface MyLeave {
  employeeId: string
  employeeName: string
  year: number
  balances: LeaveBalance[]
  requests: LeaveRequest[]
}

export interface ExpiringContract {
  employeeId: string
  employeeNumber: string
  employeeName: string
  type: ContractType
  endDate: string
}
