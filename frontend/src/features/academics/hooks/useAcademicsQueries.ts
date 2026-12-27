import { useQuery } from '@tanstack/react-query'
import { useSchoolKey, useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'
import { academicsApi } from '../api/academicsApi'

export const academicsKeys = {
  all: (school: string) => ['academics', school] as const,
  subjects: (school: string) => ['academics', school, 'subjects'] as const,
  curriculums: (school: string) => ['academics', school, 'curriculums'] as const,
  combinations: (school: string) => ['academics', school, 'combinations'] as const,
  classSubjects: (school: string, yearId: string, classId?: string) => ['academics', school, 'class-subjects', yearId, classId ?? 'all'] as const,
  teachers: (school: string, yearId: string) => ['academics', school, 'teachers', yearId] as const,
  studentSubjects: (school: string, enrollmentId: string) => ['academics', school, 'enrollment', enrollmentId] as const,
  calendars: (school: string, yearId?: string) => ['academics', school, 'calendars', yearId ?? 'all'] as const,
}

function useKeyed() {
  const school = useSchoolKey()
  return { school, enabled: school !== 'none' }
}

export function useSubjects() {
  const { school, enabled } = useKeyed()
  return useQuery({ queryKey: academicsKeys.subjects(school), queryFn: academicsApi.subjects, enabled })
}

export function useCurriculums() {
  const { school, enabled } = useKeyed()
  return useQuery({ queryKey: academicsKeys.curriculums(school), queryFn: academicsApi.curriculums, enabled })
}

export function useCombinations() {
  const { school, enabled } = useKeyed()
  return useQuery({ queryKey: academicsKeys.combinations(school), queryFn: academicsApi.combinations, enabled })
}

export function useClassSubjects(yearId?: string, classId?: string) {
  const { school, enabled } = useKeyed()
  return useQuery({
    queryKey: academicsKeys.classSubjects(school, yearId ?? '', classId),
    queryFn: () => academicsApi.classSubjects(yearId!, classId),
    enabled: enabled && Boolean(yearId),
  })
}

export function useTeacherLoads(yearId?: string) {
  const { school, enabled } = useKeyed()
  return useQuery({
    queryKey: academicsKeys.teachers(school, yearId ?? ''),
    queryFn: () => academicsApi.teachers(yearId!),
    enabled: enabled && Boolean(yearId),
  })
}

export function useStudentSubjects(enrollmentId?: string) {
  const { school, enabled } = useKeyed()
  return useQuery({
    queryKey: academicsKeys.studentSubjects(school, enrollmentId ?? ''),
    queryFn: () => academicsApi.studentSubjects(enrollmentId!),
    enabled: enabled && Boolean(enrollmentId),
  })
}

export function useActivityCalendars(yearId?: string) {
  const { school, enabled } = useKeyed()
  return useQuery({ queryKey: academicsKeys.calendars(school, yearId), queryFn: () => academicsApi.calendars(yearId), enabled })
}

/** Academic changes also refresh students (combinations) and timetables. */
export function useAcademicsMutation<V, R>(fn: (variables: V) => Promise<R>, successKey = 'common.saved') {
  return useSchoolMutation(fn, (school) => [academicsKeys.all(school), ['students', school], ['timetable', school]], successKey)
}
