import { apiDelete, apiGet, apiGetPage, apiPost, apiPut, axiosClient } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { PageResponse } from '@/core/api/types'
import type {
  AppliesTo, DebtorsReport, DiscountType, FeeCategory, FeeStructure, FeeStructureInput, Invoice, InvoiceGeneration,
  InvoiceStatus, MobilePaymentResult, Payment, PaymentMethod, PaymentStatus, ReversalRequest, ReversalStatus, Scholarship,
  ScholarshipType, Statement, StudentFeeProfile,
} from '../types'

const f = endpoints.finance

export interface InvoiceFilter {
  academicYearId?: string
  termId?: string
  status?: InvoiceStatus
  studentId?: string
  classId?: string
  q?: string
  page?: number
  size?: number
}

export interface PaymentFilter {
  status?: PaymentStatus
  methodId?: string
  from?: string
  to?: string
  studentId?: string
  q?: string
  page?: number
  size?: number
}

export interface RecordPaymentInput {
  studentId: string
  amount: number
  paymentMethodId: string
  reference?: string
  paymentDate?: string
  payerName?: string
  payerPhone?: string
}

const clean = <T extends object>(o: T) =>
  Object.fromEntries(Object.entries(o).filter(([, v]) => v !== '' && v !== undefined && v !== null)) as Partial<T>

export const financeApi = {
  categories: () => apiGet<FeeCategory[]>(f.categories),
  createCategory: (body: { name: string; code: string; appliesTo: AppliesTo }) => apiPost<FeeCategory>(f.categories, body),
  updateCategory: (id: string, body: { name: string; code: string; appliesTo: AppliesTo }) => apiPut<FeeCategory>(f.category(id), body),
  deleteCategory: (id: string) => apiDelete(f.category(id)),
  loadDefaults: () => apiPost<{ created: number }>(`${f.categories}/load-defaults`),

  structures: (academicYearId: string) => apiGet<FeeStructure[]>(f.structures, { params: { academicYearId } }),
  createStructure: (body: FeeStructureInput) => apiPost<FeeStructure>(f.structures, body),
  updateStructure: (id: string, body: FeeStructureInput) => apiPut<FeeStructure>(f.structure(id), body),
  deleteStructure: (id: string) => apiDelete(f.structure(id)),
  activateStructure: (id: string) => apiPost<FeeStructure>(`${f.structure(id)}/activate`),
  archiveStructure: (id: string) => apiPost<FeeStructure>(`${f.structure(id)}/archive`),
  duplicateStructure: (id: string) => apiPost<FeeStructure>(`${f.structure(id)}/duplicate`),
  copyStructures: (fromAcademicYearId: string, toAcademicYearId: string) =>
    apiPost<FeeStructure[]>(`${f.structures}/copy`, { fromAcademicYearId, toAcademicYearId }),

  scholarships: () => apiGet<Scholarship[]>(f.scholarships),
  saveScholarship: (id: string | undefined, body: { name: string; type: ScholarshipType; value?: number; sponsorName?: string }) =>
    id ? apiPut<Scholarship>(f.scholarship(id), body) : apiPost<Scholarship>(f.scholarships, body),
  deleteScholarship: (id: string) => apiDelete(f.scholarship(id)),

  profile: (studentId: string) => apiGet<StudentFeeProfile>(`${f.student(studentId)}/fees`),
  statement: (studentId: string) => apiGet<Statement>(`${f.student(studentId)}/statement`),
  subscribe: (studentId: string, categoryId: string, academicYearId: string) =>
    apiPost<StudentFeeProfile>(`${f.student(studentId)}/optional-fees`, { categoryId, academicYearId }),
  unsubscribe: (studentId: string, id: string) => apiDelete(`${f.student(studentId)}/optional-fees/${id}`),
  addDiscount: (studentId: string, body: { categoryId?: string; academicYearId?: string; type: DiscountType; value: number; reason: string }) =>
    apiPost<StudentFeeProfile>(`${f.student(studentId)}/discounts`, clean(body)),
  removeDiscount: (studentId: string, id: string) => apiDelete(`${f.student(studentId)}/discounts/${id}`),
  award: (studentId: string, body: { scholarshipId: string; effectiveFrom: string; effectiveTo?: string }) =>
    apiPost<StudentFeeProfile>(`${f.student(studentId)}/scholarships`, clean(body)),
  endAward: (studentId: string, id: string, date: string) =>
    apiPut<StudentFeeProfile>(`${f.student(studentId)}/scholarships/${id}/end`, undefined, { params: { date } }),

  invoices: (filter: InvoiceFilter) => apiGetPage<PageResponse<Invoice>>(f.invoices, { params: clean(filter) }),
  invoice: (id: string) => apiGet<Invoice>(f.invoice(id)),
  generate: (body: { termId: string; classId?: string; studentId?: string }) => apiPost<InvoiceGeneration>(`${f.invoices}/generate`, clean(body)),
  cancelInvoice: (id: string, reason: string) => apiPost<Invoice>(`${f.invoice(id)}/cancel`, { reason }),

  methods: () => apiGet<PaymentMethod[]>(f.paymentMethods),
  payments: (filter: PaymentFilter) => apiGetPage<PageResponse<Payment>>(f.payments, { params: clean(filter) }),
  payment: (id: string) => apiGet<Payment>(f.payment(id)),
  record: (body: RecordPaymentInput) => apiPost<Payment>(f.payments, clean(body)),
  mobile: (body: { studentId: string; amount: number; phone: string; methodCode: string }) =>
    apiPost<MobilePaymentResult>(`${f.payments}/mobile`, body),
  receipt: async (id: string) => (await axiosClient.get<Blob>(`${f.payment(id)}/receipt`, { responseType: 'blob' })).data,
  requestReversal: (paymentId: string, reason: string) => apiPost<ReversalRequest>(`${f.payment(paymentId)}/reversal-requests`, { reason }),
  reversalRequests: (status?: ReversalStatus) => apiGet<ReversalRequest[]>(f.reversalRequests, { params: clean({ status }) }),
  approveReversal: (id: string, note?: string) => apiPost<ReversalRequest>(`${f.reversalRequest(id)}/approve`, { note }),
  rejectReversal: (id: string, note: string) => apiPost<ReversalRequest>(`${f.reversalRequest(id)}/reject`, { note }),

  debtors: (filter: { classId?: string; minBalance?: number; minDaysOverdue?: number; page?: number; size?: number }) =>
    apiGet<DebtorsReport>(f.debtors, { params: clean(filter) }),
}

/** Opens a PDF blob in a new tab (or downloads it when pop-ups are blocked). */
export function openPdf(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob)
  const opened = window.open(url, '_blank')
  if (!opened) {
    const a = document.createElement('a')
    a.href = url
    a.download = fileName
    a.click()
  }
  setTimeout(() => URL.revokeObjectURL(url), 60_000)
}
