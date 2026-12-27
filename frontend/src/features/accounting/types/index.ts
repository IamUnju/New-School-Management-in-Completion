export type AccountType = 'ASSET' | 'LIABILITY' | 'EQUITY' | 'INCOME' | 'EXPENSE'
export type CashAccount = 'CASH' | 'BANK' | 'MOBILE'
export type Amount = number | string

export interface Account {
  id: string
  code: string
  name: string
  type: AccountType
  parentId?: string
  description?: string
  active: boolean
  system: boolean
  balance: Amount
}

export interface Category {
  id: string
  name: string
  accountId?: string
  accountCode?: string
  accountName?: string
}

export interface Categories {
  income: Category[]
  expense: Category[]
}

export interface Period {
  id: string
  name: string
  startDate: string
  endDate: string
  status: 'OPEN' | 'CLOSED'
  closedAt?: string
  closedByName?: string
  journals: number
}

export interface JournalSummary {
  id: string
  referenceNumber: string
  date: string
  description?: string
  sourceModule?: string
  sourceId?: string
  status: 'DRAFT' | 'POSTED' | 'REVERSED'
  amount: Amount
  reversalOf?: string
  postedAt?: string
}

export interface JournalLine {
  accountId: string
  accountCode: string
  accountName: string
  debit: Amount
  credit: Amount
  description?: string
}

export interface Journal extends JournalSummary {
  periodName?: string
  reversedBy?: string
  createdByName?: string
  lines: JournalLine[]
  totalDebit: Amount
  totalCredit: Amount
}

export interface Income {
  id: string
  categoryId: string
  categoryName?: string
  amount: Amount
  date: string
  receivedInto: CashAccount
  reference?: string
  description?: string
  journalId?: string
  journalReference?: string
  createdByName?: string
}

export type ExpenseRequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'

export interface ExpenseRequest {
  id: string
  amount: Amount
  purpose: string
  categoryId?: string
  categoryName?: string
  neededBy?: string
  status: ExpenseRequestStatus
  requestedBy: string
  requestedByName?: string
  createdAt: string
  decidedByName?: string
  decidedAt?: string
  decisionNote?: string
  waitingForRole?: string
  recorded: boolean
}

export interface ExpensePayment {
  id: string
  amount: Amount
  date: string
  paidFrom: CashAccount
  reference?: string
  journalId?: string
  journalReference?: string
}

export interface Expense {
  id: string
  requestId?: string
  categoryId: string
  categoryName?: string
  amount: Amount
  paid: Amount
  balance: Amount
  status: 'UNPAID' | 'PARTIALLY_PAID' | 'PAID'
  date: string
  supplier?: string
  description?: string
  createdByName?: string
  payments: ExpensePayment[]
}

export interface BudgetLine {
  accountId: string
  accountCode: string
  accountName: string
  accountType?: AccountType
  amount: Amount
  notes?: string
}

export interface Budget {
  id: string
  academicYearId: string
  academicYearName?: string
  name: string
  status: 'DRAFT' | 'APPROVED' | 'CLOSED'
  total: Amount
  approvedByName?: string
  approvedAt?: string
  lines: BudgetLine[]
}

export type ReportCode = 'INCOME_STATEMENT' | 'BALANCE_SHEET' | 'TRIAL_BALANCE' | 'CASH_FLOW' | 'EXPENSES' | 'BUDGET_VS_ACTUAL' | 'REVENUE'

export interface FinancialReport {
  code: ReportCode
  title: string
  schoolName: string
  currency: string
  from?: string
  to?: string
  columns: { label: string; kind: 'MONEY' | 'PERCENT' }[]
  sections: { heading: string; rows: ReportRow[]; total?: ReportRow }[]
  summary: { label: string; value?: Amount }[]
}

export interface ReportRow {
  code?: string
  label: string
  values: (Amount | null)[]
}
