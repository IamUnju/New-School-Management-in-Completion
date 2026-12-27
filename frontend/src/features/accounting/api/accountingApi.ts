import { apiGet, apiGetPage, apiPost, apiPut, axiosClient } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { PageResponse } from '@/core/api/types'
import type {
  Account, AccountType, Budget, CashAccount, Categories, Category, Expense, ExpenseRequest, ExpenseRequestStatus, FinancialReport,
  Income, Journal, JournalSummary, Period, ReportCode,
} from '../types'

const a = endpoints.accounting

function clean(params: Record<string, unknown>) {
  return Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== null && v !== ''))
}

export interface ReportQuery {
  code: ReportCode
  from?: string
  to?: string
  budgetId?: string
}

export const accountingApi = {
  setup: () => apiPost<{ accountsCreated: number; accounts: number }>(a.setup),
  accounts: () => apiGet<Account[]>(a.accounts),
  createAccount: (body: { code: string; name: string; type: AccountType; parentId?: string; description?: string; active?: boolean }) =>
    apiPost<Account>(a.accounts, body),
  updateAccount: (id: string, body: { code: string; name: string; type: AccountType; parentId?: string; description?: string; active?: boolean }) =>
    apiPut<Account>(`${a.accounts}/${id}`, body),
  categories: () => apiGet<Categories>(a.categories),
  createCategory: (kind: 'income' | 'expense', body: { name: string; accountId: string }) =>
    apiPost<Category>(`${a.categories}/${kind}`, body),
  updateCategory: (kind: 'income' | 'expense', id: string, body: { name: string; accountId: string }) =>
    apiPut<Category>(`${a.categories}/${kind}/${id}`, body),
  periods: () => apiGet<Period[]>(a.periods),
  createPeriod: (body: { name: string; startDate: string; endDate: string }) => apiPost<Period>(a.periods, body),
  closePeriod: (id: string) => apiPost<Period>(`${a.periods}/${id}/close`),
  reopenPeriod: (id: string) => apiPost<Period>(`${a.periods}/${id}/reopen`),
  journals: (params: { from?: string; to?: string; source?: string; status?: string; q?: string; page: number; size: number }) =>
    apiGetPage<PageResponse<JournalSummary>>(a.journals, { params: clean(params) }),
  journal: (id: string) => apiGet<Journal>(`${a.journals}/${id}`),
  postJournal: (body: { date: string; description: string; lines: { accountId: string; debit?: number; credit?: number; description?: string }[] }) =>
    apiPost<Journal>(a.journals, body),
  reverseJournal: (id: string, reason: string) => apiPost<Journal>(`${a.journals}/${id}/reverse`, { reason }),
  income: (params: { from?: string; to?: string; categoryId?: string; page: number; size: number }) =>
    apiGetPage<PageResponse<Income>>(a.income, { params: clean(params) }),
  recordIncome: (body: { categoryId: string; amount: number; date: string; receivedInto: CashAccount; reference?: string; description?: string }) =>
    apiPost<Income>(a.income, body),
  expenseRequests: (params: { status?: ExpenseRequestStatus; mine?: boolean; page: number; size: number }) =>
    apiGetPage<PageResponse<ExpenseRequest>>(a.expenseRequests, { params: clean(params) }),
  requestExpense: (body: { amount: number; purpose: string; categoryId?: string; neededBy?: string }) =>
    apiPost<ExpenseRequest>(a.expenseRequests, body),
  approveExpense: (id: string, note?: string) => apiPost<ExpenseRequest>(`${a.expenseRequests}/${id}/approve`, { note }),
  rejectExpense: (id: string, note?: string) => apiPost<ExpenseRequest>(`${a.expenseRequests}/${id}/reject`, { note }),
  cancelExpense: (id: string) => apiPost<ExpenseRequest>(`${a.expenseRequests}/${id}/cancel`),
  expenses: (params: { from?: string; to?: string; categoryId?: string; page: number; size: number }) =>
    apiGetPage<PageResponse<Expense>>(a.expenses, { params: clean(params) }),
  expense: (id: string) => apiGet<Expense>(`${a.expenses}/${id}`),
  recordExpense: (body: { requestId: string; categoryId: string; amount: number; date: string; supplier?: string; description?: string }) =>
    apiPost<Expense>(a.expenses, body),
  payExpense: (id: string, body: { amount: number; date: string; paidFrom: CashAccount; reference?: string }) =>
    apiPost<Expense>(`${a.expenses}/${id}/payments`, body),
  budgets: () => apiGet<Budget[]>(a.budgets),
  budget: (id: string) => apiGet<Budget>(`${a.budgets}/${id}`),
  createBudget: (body: { academicYearId: string; name: string }) => apiPost<Budget>(a.budgets, body),
  updateBudget: (id: string, body: { name: string; lines: { accountId: string; amount: number; notes?: string }[] }) =>
    apiPut<Budget>(`${a.budgets}/${id}`, body),
  approveBudget: (id: string) => apiPost<Budget>(`${a.budgets}/${id}/approve`),
  closeBudget: (id: string) => apiPost<Budget>(`${a.budgets}/${id}/close`),
  report: ({ code, ...params }: ReportQuery) => apiGet<FinancialReport>(`${a.reports}/${code}`, { params: clean(params) }),
  exportReport: async ({ code, ...params }: ReportQuery, format: 'pdf' | 'xlsx') =>
    (await axiosClient.get<Blob>(`${a.reports}/${code}/export`, { params: clean({ ...params, format }), responseType: 'blob' })).data,
}
