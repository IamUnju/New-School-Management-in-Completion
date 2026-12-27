import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useSchoolKey, useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'
import { financeApi, type InvoiceFilter, type PaymentFilter } from '../api/financeApi'
import type { ReversalStatus } from '../types'

export const financeKeys = {
  all: (school: string) => ['finance', school] as const,
}

function useKey() {
  const school = useSchoolKey()
  return { school, enabled: school !== 'none' }
}

export function useFeeCategories() {
  const { school, enabled } = useKey()
  return useQuery({ queryKey: ['finance', school, 'categories'], queryFn: financeApi.categories, enabled })
}

export function useFeeStructures(yearId?: string) {
  const { school, enabled } = useKey()
  return useQuery({ queryKey: ['finance', school, 'structures', yearId], queryFn: () => financeApi.structures(yearId!), enabled: enabled && Boolean(yearId) })
}

export function useScholarships() {
  const { school, enabled } = useKey()
  return useQuery({ queryKey: ['finance', school, 'scholarships'], queryFn: financeApi.scholarships, enabled })
}

export function useFeeProfile(studentId?: string) {
  const { school, enabled } = useKey()
  return useQuery({ queryKey: ['finance', school, 'profile', studentId], queryFn: () => financeApi.profile(studentId!), enabled: enabled && Boolean(studentId) })
}

export function useStatement(studentId?: string) {
  const { school, enabled } = useKey()
  return useQuery({ queryKey: ['finance', school, 'statement', studentId], queryFn: () => financeApi.statement(studentId!), enabled: enabled && Boolean(studentId) })
}

export function useInvoices(filter: InvoiceFilter) {
  const { school, enabled } = useKey()
  return useQuery({ queryKey: ['finance', school, 'invoices', filter], queryFn: () => financeApi.invoices(filter), enabled, placeholderData: keepPreviousData })
}

export function useInvoice(id?: string) {
  const { school, enabled } = useKey()
  return useQuery({ queryKey: ['finance', school, 'invoice', id], queryFn: () => financeApi.invoice(id!), enabled: enabled && Boolean(id) })
}

export function usePaymentMethods() {
  const { school, enabled } = useKey()
  return useQuery({ queryKey: ['finance', school, 'methods'], queryFn: financeApi.methods, enabled, staleTime: 3_600_000 })
}

export function usePayments(filter: PaymentFilter, enabled = true) {
  const { school, enabled: ready } = useKey()
  return useQuery({ queryKey: ['finance', school, 'payments', filter], queryFn: () => financeApi.payments(filter), enabled: ready && enabled, placeholderData: keepPreviousData })
}

export function useReversalRequests(status?: ReversalStatus, enabled = true) {
  const { school, enabled: ready } = useKey()
  return useQuery({ queryKey: ['finance', school, 'reversals', status], queryFn: () => financeApi.reversalRequests(status), enabled: ready && enabled })
}

export function useDebtors(filter: { classId?: string; minBalance?: number; minDaysOverdue?: number; page?: number; size?: number }) {
  const { school, enabled } = useKey()
  return useQuery({ queryKey: ['finance', school, 'debtors', filter], queryFn: () => financeApi.debtors(filter), enabled, placeholderData: keepPreviousData })
}

/** Any finance change refreshes every finance query of the school (and examination candidates, which read fees). */
export function useFinanceMutation<V, R>(fn: (variables: V) => Promise<R>, successKey = 'common.saved') {
  return useSchoolMutation(fn, (school) => [financeKeys.all(school), ['examinations', school]], successKey)
}
