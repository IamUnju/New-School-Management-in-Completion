import { useQuery } from '@tanstack/react-query'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { dashboardsApi } from '../api/dashboardsApi'

const STALE = 2 * 60_000

export function useSchoolDashboard(enabled = true) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['dashboards', school, 'school'], queryFn: dashboardsApi.school, enabled, staleTime: STALE })
}

export function useFinanceDashboard(enabled = true) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['dashboards', school, 'finance'], queryFn: dashboardsApi.finance, enabled, staleTime: STALE })
}

export function useHrDashboard(enabled = true) {
  const school = useSchoolKey()
  return useQuery({ queryKey: ['dashboards', school, 'hr'], queryFn: dashboardsApi.hr, enabled, staleTime: STALE })
}
