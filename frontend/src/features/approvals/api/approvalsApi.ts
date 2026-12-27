import { apiGet, apiGetPage, apiPost, apiPut } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { PageResponse } from '@/core/api/types'
import type { ApprovalRequest, Role, Workflow } from '../types'

const a = endpoints.approvals

export const approvalsApi = {
  inbox: () => apiGet<ApprovalRequest[]>(a.inbox),
  history: (params: { status?: string; page: number; size: number }) =>
    apiGetPage<PageResponse<ApprovalRequest>>(a.all, { params: Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== '')) }),
  approve: (id: string, comment?: string) => apiPost<ApprovalRequest>(`${a.all}/${id}/approve`, { comment }),
  reject: (id: string, comment: string) => apiPost<ApprovalRequest>(`${a.all}/${id}/reject`, { comment }),
  workflows: () => apiGet<Workflow[]>(a.workflows),
  updateWorkflow: (id: string, body: { roleIds: string[]; allowSelfApproval: boolean; active: boolean }) =>
    apiPut<Workflow>(`${a.workflows}/${id}`, body),
  roles: () => apiGet<Role[]>(a.roles),
}
