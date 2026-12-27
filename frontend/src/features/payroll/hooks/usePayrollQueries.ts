import { useQuery } from '@tanstack/react-query'
import { useSchoolKey, useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'

export function usePayrollQuery<T>(key: unknown[], fn: () => Promise<T>, enabled = true) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['payroll', school, ...key], queryFn: fn, enabled: enabled && school !== 'none' })
}

export function usePayrollMutation<V, R>(fn: (variables: V) => Promise<R>, successKey = 'common.saved') {
  return useSchoolMutation(fn, (school) => [['payroll', school]], successKey)
}
