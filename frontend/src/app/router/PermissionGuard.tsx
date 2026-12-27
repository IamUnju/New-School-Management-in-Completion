import type { ReactNode } from 'react'
import { usePermissions } from '@/core/permissions/usePermissions'
import { ForbiddenPage } from './ErrorPages'

interface PermissionGuardProps {
  /** Rendered when the user holds ANY of these permission codes. */
  anyOf: string[]
  children: ReactNode
}

export function PermissionGuard({ anyOf, children }: PermissionGuardProps) {
  const { can } = usePermissions()
  if (!can(...anyOf)) return <ForbiddenPage />
  return <>{children}</>
}
