import type { Amount, PaymentMethod, Statement } from '@/features/finance/types'

/** A child the signed-in parent follows, or the signed-in student themself ({@code self}). */
export interface PortalChild {
  studentId: string
  admissionNumber: string
  fullName: string
  gender?: string
  status: string
  classId?: string
  className?: string
  gradeLevelName?: string
  self: boolean
}

export interface PortalAttendance {
  from: string
  to: string
  present: number
  absent: number
  /** null when no day was marked yet this term */
  percent?: Amount | null
}

export interface PortalFees {
  controlNumber?: string
  currencyCode: string
  balance: Amount
  termBilled?: Amount | null
  termPaid?: Amount | null
  arrears?: Amount | null
  percentPaid?: Amount | null
}

export interface PortalExamNumber {
  examinationId: string
  examinationName: string
  examinationStatus: string
  number: string
  status: 'ACTIVE' | 'CANCELLED'
  issuedAt: string
}

export interface ResultPoint {
  reportCardId: string
  examinationName: string
  termName?: string
  academicYearName?: string
  average?: Amount | null
  grade?: string
  division?: string
  totalPoints?: Amount | null
  classPosition?: number
  classSize?: number
  publishedAt?: string
}

export type CalendarKind = 'EVENT' | 'HOLIDAY' | 'EXAM'

export interface PortalCalendarItem {
  kind: CalendarKind
  id: string
  title: string
  type: string
  startDate: string
  endDate?: string
  start?: string
  end?: string
  allDay: boolean
  location?: string
}

export interface PortalAnnouncement {
  id: string
  title: string
  content: string
  publishedAt?: string
  expiresAt?: string
}

export interface ChildOverview {
  child: PortalChild
  academicYearName?: string
  termName?: string
  attendance?: PortalAttendance | null
  fees: PortalFees
  examNumbers: PortalExamNumber[]
  results: ResultPoint[]
  upcoming: PortalCalendarItem[]
  activeAnnouncements: number
}

export interface PortalFeesResponse {
  statement: Statement
  mobileMethods: PaymentMethod[]
}

export interface PayNowInput {
  amount: number
  phone: string
  methodCode: string
}

export interface PayNowResult {
  status: 'SENT' | 'COMPLETED'
  requestId?: string
  controlNumber: string
  message?: string
}
