import { apiGet } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { FinanceDashboard, HrDashboard, SchoolDashboard } from '../types'

/** Dashboards are cached on the server for two minutes per school. */
export const dashboardsApi = {
  school: () => apiGet<SchoolDashboard>(endpoints.dashboards.school),
  finance: () => apiGet<FinanceDashboard>(endpoints.dashboards.finance),
  hr: () => apiGet<HrDashboard>(endpoints.dashboards.hr),
}
