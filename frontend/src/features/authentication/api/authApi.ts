import { apiDelete, apiGet, apiGetPage, apiPost, apiPut } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { PageResponse } from '@/core/api/types'
import type { LoginResponse, SessionUser } from '@/core/auth/types'
import type {
  CreateUserInput, OtpRequest, OtpRequestResponse, OtpVerifyRequest, PasswordLoginRequest, PermissionInfo, Role, RoleInput,
  UpdateUserInput, UserAccount,
} from '../types'

export const authApi = {
  login: (body: PasswordLoginRequest) => apiPost<LoginResponse>(endpoints.auth.login, body),
  requestOtp: (body: OtpRequest) => apiPost<OtpRequestResponse>(endpoints.auth.otpRequest, body),
  verifyOtp: (body: OtpVerifyRequest) => apiPost<LoginResponse>(endpoints.auth.otpVerify, body),
  logout: (refreshToken: string) => apiPost<void>(endpoints.auth.logout, { refreshToken }),
  requestPasswordReset: (identifier: string) => apiPost<OtpRequestResponse>(endpoints.auth.passwordResetRequest, { identifier }),
  confirmPasswordReset: (body: { identifier: string; code: string; newPassword: string }) =>
    apiPost<void>(endpoints.auth.passwordResetConfirm, body),
  me: () => apiGet<SessionUser>(endpoints.account.me),
  changePassword: (body: { currentPassword: string; newPassword: string }) => apiPost<void>(endpoints.account.password, body),
}

export const usersApi = {
  search: (params: { q?: string; active?: boolean; roleId?: string; page?: number; size?: number; sort?: string }) =>
    apiGetPage<PageResponse<UserAccount>>(endpoints.identity.users, { params }),
  create: (body: CreateUserInput) => apiPost<UserAccount>(endpoints.identity.users, body),
  update: (id: string, body: UpdateUserInput) => apiPut<UserAccount>(endpoints.identity.user(id), body),
  assignRoles: (id: string, roleIds: string[]) => apiPut<UserAccount>(`${endpoints.identity.user(id)}/roles`, { roleIds }),
  activate: (id: string) => apiPost<UserAccount>(`${endpoints.identity.user(id)}/activate`),
  deactivate: (id: string) => apiPost<UserAccount>(`${endpoints.identity.user(id)}/deactivate`),
  resetPassword: (id: string, newPassword: string) =>
    apiPost<void>(`${endpoints.identity.user(id)}/reset-password`, { newPassword }),
  roles: () => apiGet<Role[]>(endpoints.identity.roles),
  createRole: (body: RoleInput) => apiPost<Role>(endpoints.identity.roles, body),
  updateRole: (id: string, body: RoleInput) => apiPut<Role>(endpoints.identity.role(id), body),
  deleteRole: (id: string) => apiDelete(endpoints.identity.role(id)),
  permissions: () => apiGet<PermissionInfo[]>(endpoints.identity.permissions),
}
