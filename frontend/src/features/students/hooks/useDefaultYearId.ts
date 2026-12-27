import { useAcademicYears } from '@/features/school/hooks/useSchoolQueries'

/** The current academic year's id (or the latest year), once years are loaded. */
export function useDefaultYearId() {
  const years = useAcademicYears()
  return years.data?.find((year) => year.current)?.id ?? years.data?.[0]?.id
}
