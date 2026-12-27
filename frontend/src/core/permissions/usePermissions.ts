import { useCallback } from 'react'
import { useAuthStore } from '@/core/auth/authStore'
import type { SessionUser } from '@/core/auth/types'

export function hasAnyPermission(user: SessionUser | null, required: readonly string[] | undefined): boolean {
  if (!user) return false
  if (!required || required.length === 0) return true
  if (user.superAdministrator) return true
  return required.some((code) => user.permissions.includes(code))
}

export function usePermissions() {
  const user = useAuthStore((state) => state.user)
  const can = useCallback((...codes: string[]) => hasAnyPermission(user, codes), [user])
  return { user, can }
}
