export interface SystemPing {
  status: string
  version: string
  serverTime: string
}

export type Amount = string | number

export interface CountRow { label: string; count: number }
export interface AmountRow { label: string; amount: Amount; count: number }
export interface DayAmount { date: string; amount: Amount }
export interface DayAttendance { date: string; marked: number; present: number; late: number; absent: number; rate?: Amount | null }
export interface GradeCollection { gradeName: string; students: number; billed: Amount; paid: Amount; balance: Amount; percentPaid?: Amount | null }
export interface Upcoming { id: string; title: string; type: string; start: string; location?: string }
export interface FeeSummary { billed: Amount; paid: Amount; balance: Amount; percentPaid: Amount }

export interface SchoolDashboard {
  generatedAt: string
  currencyCode: string
  academicYearName?: string
  termName?: string
  students: { active: number; female: number; male: number; boarders: number; byLevel: CountRow[]; byGrade: CountRow[] }
  attendanceToday: DayAttendance
  attendanceTrend: DayAttendance[]
  /** absent when the viewer may not see fees */
  termFees?: FeeSummary | null
  collectedToday?: Amount | null
  collectedThisMonth?: Amount | null
  feesByGrade: GradeCollection[]
  staff: { active: number; teachers: number; onLeaveToday: number }
  latestResults?: { examinationName: string; average?: Amount | null; classes: { className: string; average: Amount; students: number }[] } | null
  upcoming: Upcoming[]
}

export type AgeingBucketCode = 'NOT_DUE' | '1_30' | '31_60' | '61_90' | 'OVER_90'

export interface FinanceDashboard {
  generatedAt: string
  currencyCode: string
  termName?: string
  collectedToday: Amount
  collectedThisMonth: Amount
  collectedThisTerm: Amount
  termFees: FeeSummary
  outstanding: Amount
  debtors: number
  dailyCollections: DayAmount[]
  collectionsByMethod: AmountRow[]
  feesByGrade: GradeCollection[]
  ageing: { bucket: AgeingBucketCode; amount: Amount; invoices: number }[]
  cash: { cash: Amount; bank: Amount; mobile: Amount; total: Amount }
  expensesThisMonth: Amount
}

export interface HrDashboard {
  generatedAt: string
  currencyCode: string
  totalStaff: number
  teachers: number
  nonTeaching: number
  byDepartment: CountRow[]
  byStatus: CountRow[]
  byGender: CountRow[]
  attendanceToday: { marked: number; present: number; late: number; absent: number; onLeave: number }
  onLeaveToday: number
  pendingLeaveRequests: number
  contractsEnding: { employeeId: string; employeeName: string; contractType: string; endDate: string }[]
  /** empty when the viewer may not see salaries */
  payroll: { periodName: string; startDate: string; status: string; employees: number; gross: Amount; deductions: Amount; net: Amount; employerContributions: Amount }[]
}
