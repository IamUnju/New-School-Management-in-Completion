import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useSchoolKey, useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'
import { examinationsApi } from '../api/examinationsApi'
import type { CandidateFilter } from '../types'

export function useExaminations(yearId?: string) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['examinations', school, 'list', yearId], queryFn: () => examinationsApi.list(yearId), enabled: school !== 'none' && Boolean(yearId) })
}

export function useCandidates(id: string | undefined, params: { classId?: string; filter: CandidateFilter; q?: string; page: number; size: number }) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: ['examinations', school, 'candidates', id, params],
    queryFn: () => examinationsApi.candidates(id!, params),
    enabled: school !== 'none' && Boolean(id),
    placeholderData: keepPreviousData,
  })
}

export function useReviewQueue() {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['examinations', school, 'review'], queryFn: examinationsApi.reviewQueue, enabled: school !== 'none' })
}

export function useExaminationMutation<V, R>(fn: (variables: V) => Promise<R>, successKey = 'common.saved') {
  return useSchoolMutation(fn, (school) => [['examinations', school]], successKey)
}
