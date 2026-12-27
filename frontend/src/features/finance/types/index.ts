export type AppliesTo = 'ALL' | 'BOARDERS' | 'DAY_SCHOLARS' | 'OPTIONAL'
export const APPLIES_TO: AppliesTo[] = ['ALL', 'BOARDERS', 'DAY_SCHOLARS', 'OPTIONAL']
export type StructureStatus = 'DRAFT' | 'ACTIVE' | 'ARCHIVED'
export type InvoiceStatus = 'DRAFT' | 'ISSUED' | 'PARTIALLY_PAID' | 'PAID' | 'CANCELLED'
export const INVOICE_STATUSES: InvoiceStatus[] = ['ISSUED', 'PARTIALLY_PAID', 'PAID', 'CANCELLED']
export type PaymentStatus = 'PENDING' | 'CONFIRMED' | 'FAILED' | 'REVERSED'
export type DiscountType = 'PERCENTAGE' | 'FIXED'
export type ScholarshipType = 'FULL' | 'PERCENTAGE' | 'FIXED'
export type ReversalStatus = 'PENDING' | 'APPROVED' | 'REJECTED'

/** Money is a decimal string or number from the API. */
export type Amount = string | number

export interface FeeCategory {
  id: string
  name: string
  code: string
  appliesTo: AppliesTo
}

export interface FeeStructureItem {
  id: string
  categoryId: string
  categoryName: string
  categoryCode: string
  appliesTo: AppliesTo
  termId?: string
  termName?: string
  amount: Amount
  dueDate?: string
}

export interface FeeStructure {
  id: string
  academicYearId: string
  gradeLevelId: string
  gradeLevelName?: string
  name: string
  effectiveFrom: string
  effectiveTo?: string
  status: StructureStatus
  total: Amount
  items: FeeStructureItem[]
}

export interface FeeStructureInput {
  academicYearId: string
  gradeLevelId: string
  name: string
  effectiveFrom: string
  effectiveTo?: string
  items: { categoryId: string; termId?: string; amount: number; dueDate?: string }[]
}

export interface Scholarship {
  id: string
  name: string
  type: ScholarshipType
  value?: Amount
  sponsorName?: string
  students: number
}

export interface StudentFeeProfile {
  studentId: string
  controlNumber: string
  currencyCode: string
  totalBilled: Amount
  totalPaid: Amount
  balance: Amount
  credit: Amount
  optionalFees: { id: string; categoryId: string; categoryName: string; academicYearId: string }[]
  discounts: { id: string; categoryId?: string; categoryName?: string; academicYearId?: string; type: DiscountType; value: Amount; reason: string }[]
  scholarships: { id: string; scholarshipId: string; scholarshipName: string; type: ScholarshipType; value?: Amount; effectiveFrom: string; effectiveTo?: string }[]
}

export interface Invoice {
  id: string
  invoiceNumber: string
  studentId: string
  studentName?: string
  admissionNumber?: string
  academicYearId: string
  termId?: string
  termName?: string
  invoiceDate: string
  dueDate?: string
  totalAmount: Amount
  discountAmount: Amount
  paidAmount: Amount
  balance: Amount
  status: InvoiceStatus
  items?: { id: string; categoryName: string; description?: string; unitAmount: Amount; discountAmount: Amount; totalAmount: Amount }[]
}

export interface InvoiceGeneration {
  created: number
  alreadyInvoiced: number
  withoutStructure: number
  nothingToBill: number
  totalBilled: Amount
}

export interface Payment {
  id: string
  studentId: string
  studentName?: string
  admissionNumber?: string
  amount: Amount
  allocatedAmount: Amount
  unallocatedAmount: Amount
  paymentDate: string
  paymentMethodId: string
  methodName: string
  reference: string
  payerName?: string
  payerPhone?: string
  status: PaymentStatus
  automatic: boolean
  receiptNumber?: string
  allocations?: { invoiceId: string; invoiceNumber: string; amount: Amount }[]
  reversal?: { reference: string; reason: string; reversedAt: string }
  reversalPending: boolean
}

export interface PaymentMethod {
  id: string
  code: string
  name: string
  manualEntry: boolean
  mobileMoney: boolean
}

export interface ReversalRequest {
  id: string
  paymentId: string
  receiptNumber?: string
  studentId: string
  studentName: string
  amount: Amount
  methodName: string
  paymentReference: string
  reason: string
  requestedBy: string
  requestedByName: string
  requestedAt: string
  status: ReversalStatus
  decidedByName?: string
  decidedAt?: string
  decisionNote?: string
}

export interface StatementEntry {
  date: string
  type: 'INVOICE' | 'PAYMENT' | 'REVERSAL'
  sourceId: string
  reference: string
  description: string
  debit: Amount
  credit: Amount
  runningBalance: Amount
}

export interface Statement {
  studentId: string
  studentName: string
  admissionNumber: string
  controlNumber: string
  currencyCode: string
  totalBilled: Amount
  totalPaid: Amount
  balance: Amount
  credit: Amount
  entries: StatementEntry[]
  invoices: Invoice[]
  payments: Payment[]
}

export interface Ageing {
  notDue: Amount
  days1To30: Amount
  days31To60: Amount
  days61To90: Amount
  over90: Amount
}

export interface Debtor {
  studentId: string
  studentName?: string
  admissionNumber?: string
  classId?: string
  className?: string
  contactName?: string
  contactPhone?: string
  openInvoices: number
  oldestDueDate?: string
  daysOverdue: number
  balance: Amount
  ageing: Ageing
}

export interface DebtorsReport {
  summary: { students: number; totalOutstanding: Amount; ageing: Ageing }
  debtors: import('@/core/api/types').PageResponse<Debtor>
}

export interface MobilePaymentResult {
  status: 'SENT' | 'COMPLETED'
  requestId: string
  controlNumber: string
  message?: string
  payment?: Payment
}
