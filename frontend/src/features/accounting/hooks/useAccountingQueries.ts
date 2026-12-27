import { useQuery } from '@tanstack/react-query'
import { useSchoolKey, useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'
import { accountingApi } from '../api/accountingApi'

export function useAccounts() {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['accounting', school, 'accounts'], queryFn: accountingApi.accounts, enabled: school !== 'none' })
}

export function useCategories() {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['accounting', school, 'categories'], queryFn: accountingApi.categories, enabled: school !== 'none' })
}

/** Mutation that refreshes everything accounting shows (balances, journals and reports move together). */
export function useAccountingMutation<V, R>(fn: (v: V) => Promise<R>, successKey = 'common.saved') {
  return useSchoolMutation(fn, (school) => [['accounting', school], ['approvals']], successKey)
}
