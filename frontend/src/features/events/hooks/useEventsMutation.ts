import { useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'

/** Mutation that refreshes the calendar, events, announcements and holidays of the school. */
export function useEventsMutation<V, R>(fn: (v: V) => Promise<R>, key = 'common.saved') {
  return useSchoolMutation(fn, (school) => [['events', school]], key)
}
