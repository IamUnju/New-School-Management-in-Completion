import { apiGet } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { SystemPing } from '../types'

export const systemApi = {
  ping: () => apiGet<SystemPing>(endpoints.system.ping),
}
