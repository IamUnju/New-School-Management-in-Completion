export interface SessionUser {
  userId: string
  username: string
  displayName: string
  schoolId: string | null
  schoolName: string | null
  roles: string[]
  permissions: string[]
  superAdministrator: boolean
}

export interface AuthTokens {
  accessToken: string
  accessTokenExpiresAt: string
  refreshToken: string
}

export interface LoginResponse extends AuthTokens {
  user: SessionUser
}
