export interface PasswordLoginRequest {
  identifier: string
  password: string
}

export interface OtpRequest {
  phone: string
}

export interface OtpVerifyRequest {
  phone: string
  code: string
}

export interface OtpRequestResponse {
  expiresInSeconds: number
}

export interface RoleRef {
  id: string
  name: string
}

export interface UserAccount {
  id: string
  username: string
  email?: string
  phone?: string
  firstName?: string
  lastName?: string
  active: boolean
  lastLoginAt?: string
  createdAt: string
  roles: RoleRef[]
}

export interface Role {
  id: string
  name: string
  description?: string
  permissionCodes: string[]
}

export interface PermissionInfo {
  code: string
  moduleName: string
  description?: string
}

export interface CreateUserInput {
  username: string
  email?: string
  phone?: string
  firstName: string
  lastName: string
  password: string
  roleIds: string[]
}

export interface UpdateUserInput {
  email?: string
  phone?: string
  firstName: string
  lastName: string
}

export interface RoleInput {
  name: string
  description?: string
  permissionCodes: string[]
}
