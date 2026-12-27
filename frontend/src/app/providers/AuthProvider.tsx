import { useEffect, type ReactNode } from 'react'
import { useAuthStore } from '@/core/auth/authStore'
import { apiGet } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { SessionUser } from '@/core/auth/types'

/**
 * Keeps auth state consistent: refreshes the signed-in user's roles and permissions once on start
 * (an administrator may have changed them), and mirrors sign-out across browser tabs.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  useEffect(() => {
    if (useAuthStore.getState().accessToken) {
      apiGet<SessionUser>(endpoints.account.me)
        .then((user) => useAuthStore.getState().setUser(user))
        .catch(() => undefined) // a 401 is handled by the refresh interceptor
    }
    const onStorage = (event: StorageEvent) => {
      if (event.key === 'sms-auth') void useAuthStore.persist.rehydrate()
    }
    window.addEventListener('storage', onStorage)
    return () => window.removeEventListener('storage', onStorage)
  }, [])
  return <>{children}</>
}
