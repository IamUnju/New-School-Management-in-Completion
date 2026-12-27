import { useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'
import { studentKeys } from './useStudentQueries'

/** Mutation with toast feedback that refreshes all cached student data of the school. */
export function useStudentMutation<TVariables, TResult>(fn: (variables: TVariables) => Promise<TResult>, successKey = 'common.saved') {
  return useSchoolMutation(fn, (school) => [studentKeys.all(school)], successKey)
}
