import { useMutation, useQuery, useQueryClient, type QueryKey } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { problemMessage } from '@/core/api/axiosClient'
import { toast } from '@/core/hooks/useToast'
import { useAuthStore } from '@/core/auth/authStore'
import { platformApi, schoolApi } from '../api/schoolApi'

/** Query keys include the selected school so a Super Administrator never sees another school's cache. */
export function useSchoolKey() {
  const schoolId = useAuthStore((state) => state.selectedSchoolId ?? state.user?.schoolId ?? 'none')
  return schoolId
}

export const schoolKeys = {
  all: (school: string) => ['school', school] as const,
  profile: (school: string) => ['school', school, 'profile'] as const,
  settings: (school: string) => ['school', school, 'settings'] as const,
  years: (school: string) => ['school', school, 'years'] as const,
  levels: (school: string) => ['school', school, 'levels'] as const,
  streams: (school: string) => ['school', school, 'streams'] as const,
  classes: (school: string, yearId?: string) => ['school', school, 'classes', yearId ?? 'all'] as const,
  classrooms: (school: string) => ['school', school, 'classrooms'] as const,
  platformSchools: (q: string, page: number) => ['platform', 'schools', q, page] as const,
}

export function useCurrentSchool(enabled = true) {
  const school = useSchoolKey()
  return useQuery({ queryKey: schoolKeys.profile(school), queryFn: schoolApi.current, enabled: enabled && school !== 'none' })
}

export function useSettings() {
  const school = useSchoolKey()
  return useQuery({ queryKey: schoolKeys.settings(school), queryFn: schoolApi.settings, enabled: school !== 'none' })
}

export function useAcademicYears() {
  const school = useSchoolKey()
  return useQuery({ queryKey: schoolKeys.years(school), queryFn: schoolApi.academicYears, enabled: school !== 'none' })
}

export function useEducationLevels() {
  const school = useSchoolKey()
  return useQuery({ queryKey: schoolKeys.levels(school), queryFn: schoolApi.levels, enabled: school !== 'none' })
}

export function useStreams() {
  const school = useSchoolKey()
  return useQuery({ queryKey: schoolKeys.streams(school), queryFn: schoolApi.streams, enabled: school !== 'none' })
}

export function useClasses(academicYearId?: string) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: schoolKeys.classes(school, academicYearId),
    queryFn: () => schoolApi.classes(academicYearId),
    enabled: school !== 'none' && Boolean(academicYearId),
  })
}

export function useClassrooms() {
  const school = useSchoolKey()
  return useQuery({ queryKey: schoolKeys.classrooms(school), queryFn: schoolApi.classrooms, enabled: school !== 'none' })
}

export function usePlatformSchools(q: string, page: number) {
  return useQuery({
    queryKey: schoolKeys.platformSchools(q, page),
    queryFn: () => platformApi.schools({ q: q || undefined, page, size: 20 }),
    placeholderData: (previous) => previous,
  })
}

/**
 * Mutation that shows a success/error toast and refreshes the given queries.
 * Errors are also returned so forms can display the RFC 7807 detail inline.
 */
export function useSchoolMutation<TVariables, TResult>(
  mutationFn: (variables: TVariables) => Promise<TResult>,
  invalidate: (school: string) => QueryKey[],
  successKey = 'common.saved',
) {
  const queryClient = useQueryClient()
  const school = useSchoolKey()
  const { t } = useTranslation()
  return useMutation({
    mutationFn,
    onSuccess: async () => {
      await Promise.all(invalidate(school).map((queryKey) => queryClient.invalidateQueries({ queryKey })))
      toast.success(t(successKey))
    },
    onError: (error) => toast.error(problemMessage(error, t('common.failed'))),
  })
}
