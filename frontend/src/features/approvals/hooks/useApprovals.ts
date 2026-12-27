import { useQuery } from '@tanstack/react-query'
import { useSchoolKey, useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'
import { approvalsApi } from '../api/approvalsApi'

/** Requests waiting for the signed-in user (refreshed every minute so the bell stays current). */
export function useApprovalInbox(enabled = true) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: ['approvals', school, 'inbox'],
    queryFn: approvalsApi.inbox,
    enabled: enabled && school !== 'none',
    refetchInterval: 60_000,
  })
}

/**
 * A decision changes the request and the document behind it (payroll run, reversal, expense, results),
 * so every module cache of the school is refreshed.
 */
export function useApprovalMutation<V, R>(fn: (v: V) => Promise<R>, successKey = 'common.saved') {
  return useSchoolMutation(fn, (school) => [
    ['approvals'], ['accounting', school], ['finance', school], ['payroll', school], ['examinations', school], ['results', school],
  ], successKey)
}
