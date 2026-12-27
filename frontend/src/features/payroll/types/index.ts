export type Amount = number | string
export type ComponentType = 'EARNING' | 'DEDUCTION' | 'EMPLOYER_CONTRIBUTION'
export type CalculationType = 'FIXED' | 'PERCENT_OF_BASIC' | 'PERCENT_OF_GROSS' | 'TAX_TABLE'
export const COMPONENT_TYPES: ComponentType[] = ['EARNING', 'DEDUCTION', 'EMPLOYER_CONTRIBUTION']
export const CALCULATION_TYPES: CalculationType[] = ['FIXED', 'PERCENT_OF_BASIC', 'PERCENT_OF_GROSS', 'TAX_TABLE']
export type RunStatus = 'DRAFT' | 'CALCULATED' | 'APPROVED' | 'PAID' | 'CANCELLED'

export interface Rate {
  effectiveFrom: string
  effectiveTo?: string
  lowerBound?: Amount
  upperBound?: Amount
  fixedAmount: Amount
  ratePercent: Amount
}

export interface SalaryComponent {
  id: string
  code: string
  name: string
  type: ComponentType
  calculation: CalculationType
  taxable: boolean
  statutory: boolean
  active: boolean
  sortOrder: number
  rates: Rate[]
}

export interface Structure {
  id: string
  name: string
  description?: string
  active: boolean
  components: { componentId: string; code: string; name: string; type: ComponentType; defaultAmount?: Amount }[]
  employees: number
}

export interface Assignment {
  id: string
  structureId: string
  structureName: string
  basicSalary: Amount
  effectiveFrom: string
  effectiveTo?: string
}

export interface EmployeeSalary {
  employeeId: string
  employeeNumber: string
  employeeName: string
  departmentName?: string
  status: string
  bankAccount: boolean
  current?: Assignment
  extraComponents: number
}

export interface EmployeeComponent {
  id: string
  componentId: string
  code: string
  name: string
  type: ComponentType
  amount?: Amount
  effectiveFrom: string
  effectiveTo?: string
  note?: string
  current: boolean
}

export interface EmployeePayroll {
  employee: EmployeeSalary
  assignments: Assignment[]
  components: EmployeeComponent[]
}

export interface RunSummary {
  id: string
  periodId: string
  periodName: string
  periodStart: string
  runNumber: number
  status: RunStatus
  employees: number
  totalGross: Amount
  totalDeductions: Amount
  totalNet: Amount
  totalEmployerContributions: Amount
  calculatedAt?: string
  approvedAt?: string
  paidAt?: string
  paymentDate?: string
  paymentReference?: string
  calculatedByMe: boolean
  notes?: string
}

export interface Period {
  id: string
  name: string
  startDate: string
  endDate: string
  workingDays: number
  status: 'OPEN' | 'CLOSED'
  runs: RunSummary[]
}

export interface PayrollRecord {
  id: string
  runId: string
  periodName: string
  runStatus: RunStatus
  employeeId: string
  employeeNumber: string
  employeeName: string
  departmentName?: string
  bankName?: string
  bankAccountNumber?: string
  workingDays: number
  unpaidLeaveDays: Amount
  unpaidLeaveDeduction: Amount
  basicSalary: Amount
  grossSalary: Amount
  taxableIncome: Amount
  totalDeductions: Amount
  netSalary: Amount
  employerContributions: Amount
  items: { code: string; name: string; type: ComponentType; amount: Amount }[]
}

export interface Statutory {
  runId: string
  periodName: string
  status: RunStatus
  lines: { code: string; name: string; type: ComponentType; employees: number; total: Amount }[]
  employees: { employeeNumber: string; employeeName: string; tinNumber?: string; nssfNumber?: string; grossSalary: Amount; amounts: Record<string, Amount> }[]
}
