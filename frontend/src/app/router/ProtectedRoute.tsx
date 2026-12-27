import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import { useIsAuthenticated } from '@/core/auth/authStore'

/** Redirects to /login when there is no session. */
export function ProtectedRoute({ children }: { children: ReactNode }) {
  const authenticated = useIsAuthenticated()
  const location = useLocation()
  if (!authenticated) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  return <>{children}</>
}
