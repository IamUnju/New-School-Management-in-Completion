import { useQuery } from '@tanstack/react-query'
import { useSchoolKey, useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'
import { hrApi } from '../api/hrApi'
import type { EmployeeFilter } from '../types'

export const hrKeys = {
  all: (school: string) => ['hr', school] as const,
  employees: (school: string, filter: EmployeeFilter) => ['hr', school, 'employees', filter] as const,
  departments: (school: string) => ['hr', school, 'departments'] as const,
  positions: (school: string) => ['hr', school, 'positions'] as const,
}

export function useEmployees(filter: EmployeeFilter, enabled = true) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: hrKeys.employees(school, filter),
    queryFn: () => hrApi.employees(filter),
    enabled: enabled && school !== 'none',
    placeholderData: (previous) => previous,
  })
}

export function useDepartments() {
  const school = useSchoolKey()
  return useQuery({ queryKey: hrKeys.departments(school), queryFn: hrApi.departments, enabled: school !== 'none' })
}

export function usePositions() {
  const school = useSchoolKey()
  return useQuery({ queryKey: hrKeys.positions(school), queryFn: hrApi.positions, enabled: school !== 'none' })
}

/** HR changes also refresh academics (teacher lists) and core classes (class teacher names). */
export function useHrMutation<V, R>(fn: (variables: V) => Promise<R>, successKey = 'common.saved') {
  return useSchoolMutation(fn, (school) => [hrKeys.all(school), ['academics', school], ['school', school]], successKey)
}

export function useHrQuery<T>(key: unknown[], fn: () => Promise<T>, enabled = true) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['hr', school, ...key], queryFn: fn, enabled: enabled && school !== 'none' })
}
