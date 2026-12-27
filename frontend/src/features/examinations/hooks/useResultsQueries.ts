import { useQuery } from '@tanstack/react-query'
import { useSchoolKey, useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'
import { assessmentsApi, gradingApi, myAssignmentsApi, papersApi, resultsApi } from '../api/resultsApi'

export function useGradingSystems() {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['examinations', school, 'grading'], queryFn: gradingApi.systems, enabled: school !== 'none' })
}

export function useAssessmentTypes() {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['examinations', school, 'types'], queryFn: gradingApi.types, enabled: school !== 'none' })
}

export function useTeaching(termId?: string) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['assessments', school, 'teaching', termId], queryFn: () => assessmentsApi.teaching(termId!), enabled: school !== 'none' && Boolean(termId) })
}

export function useAssessments(termId?: string, classSubjectId?: string) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: ['assessments', school, 'list', termId, classSubjectId],
    queryFn: () => assessmentsApi.list({ termId: termId!, classSubjectId }),
    enabled: school !== 'none' && Boolean(termId) && Boolean(classSubjectId),
  })
}

export function useMarkSheet(id?: string) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['assessments', school, 'marks', id], queryFn: () => assessmentsApi.marks(id!), enabled: school !== 'none' && Boolean(id) })
}

export function useExamSubjects(examId?: string) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['examinations', school, 'subjects', examId], queryFn: () => papersApi.subjects(examId!), enabled: school !== 'none' && Boolean(examId) })
}

export function useSchedule(examId?: string) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['examinations', school, 'schedule', examId], queryFn: () => papersApi.schedule(examId!), enabled: school !== 'none' && Boolean(examId) })
}

export function useResultsOverview(examId?: string) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['examinations', school, 'results', examId], queryFn: () => resultsApi.overview(examId!), enabled: school !== 'none' && Boolean(examId) })
}

export function useBroadsheet(examId?: string, classId?: string) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: ['examinations', school, 'broadsheet', examId, classId],
    queryFn: () => resultsApi.broadsheet(examId!, classId!),
    enabled: school !== 'none' && Boolean(examId) && Boolean(classId),
  })
}

export function useReportCard(id?: string) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['examinations', school, 'reportCard', id], queryFn: () => resultsApi.reportCard(id!), enabled: school !== 'none' && Boolean(id) })
}

export function useStudentReportCards(studentId?: string) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['examinations', school, 'studentCards', studentId], queryFn: () => resultsApi.ofStudent(studentId!), enabled: school !== 'none' && Boolean(studentId) })
}

export function useMyAssignments() {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['assessments', school, 'mine'], queryFn: myAssignmentsApi.list, enabled: school !== 'none' })
}

/** Mutation that refreshes examination and assessment queries. */
export function useResultsMutation<V, R>(fn: (variables: V) => Promise<R>, successKey = 'common.saved') {
  return useSchoolMutation(fn, (school) => [['examinations', school], ['assessments', school]], successKey)
}
