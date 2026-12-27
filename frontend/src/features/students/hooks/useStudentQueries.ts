import { useQuery } from '@tanstack/react-query'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { studentsApi } from '../api/studentsApi'
import type { StudentFilter } from '../types'

/** Keys start with the school so a Super Administrator switching schools never sees cached data of another. */
export const studentKeys = {
  all: (school: string) => ['students', school] as const,
  list: (school: string, filter: StudentFilter) => ['students', school, 'list', filter] as const,
  student: (school: string, id: string) => ['students', school, 'student', id] as const,
  part: (school: string, id: string, part: string) => ['students', school, 'student', id, part] as const,
  register: (school: string, classId: string, date: string) => ['students', school, 'register', classId, date] as const,
  guardians: (school: string, q: string) => ['students', school, 'guardians', q] as const,
}

export function useStudents(filter: StudentFilter) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: studentKeys.list(school, filter),
    queryFn: () => studentsApi.search(filter),
    enabled: school !== 'none',
    placeholderData: (previous) => previous,
  })
}

export function useStudent(id: string) {
  const school = useSchoolKey()
  return useQuery({ queryKey: studentKeys.student(school, id), queryFn: () => studentsApi.get(id), enabled: school !== 'none' })
}

/** One tab of the profile (enrollments, transfers, documents ...), loaded only when shown. */
export function useStudentPart<T>(id: string, part: string, load: () => Promise<T>, enabled = true) {
  const school = useSchoolKey()
  return useQuery({ queryKey: studentKeys.part(school, id, part), queryFn: load, enabled: enabled && school !== 'none' })
}

export function useRegister(classId: string | undefined, date: string) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: studentKeys.register(school, classId ?? '', date),
    queryFn: () => studentsApi.register(classId!, date),
    enabled: school !== 'none' && Boolean(classId) && Boolean(date),
  })
}

export function useGuardianSearch(q: string) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: studentKeys.guardians(school, q),
    queryFn: () => studentsApi.searchGuardians(q),
    enabled: school !== 'none' && q.trim().length >= 3,
  })
}

/** Loads the authenticated photo as an object URL. */
export function useStudentPhoto(id: string, hasPhoto: boolean, version: string) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: [...studentKeys.part(school, id, 'photo'), version],
    queryFn: async () => URL.createObjectURL(await studentsApi.photo(id)),
    enabled: hasPhoto && school !== 'none',
    staleTime: 5 * 60_000,
  })
}
