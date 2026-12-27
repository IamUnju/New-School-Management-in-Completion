import { useQuery } from '@tanstack/react-query'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { usersApi } from '../api/authApi'

export const userKeys = {
  users: (school: string, q: string, page: number) => ['identity', school, 'users', q, page] as const,
  allUsers: (school: string) => ['identity', school, 'users'] as const,
  roles: (school: string) => ['identity', school, 'roles'] as const,
  permissions: ['identity', 'permissions'] as const,
}

export function useUsers(q: string, page: number) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: userKeys.users(school, q, page),
    queryFn: () => usersApi.search({ q: q || undefined, page, size: 20 }),
    enabled: school !== 'none',
    placeholderData: (previous) => previous,
  })
}

export function useRoles() {
  const school = useSchoolKey()
  return useQuery({ queryKey: userKeys.roles(school), queryFn: usersApi.roles, enabled: school !== 'none' })
}

export function usePermissionCatalogue(enabled = true) {
  return useQuery({ queryKey: userKeys.permissions, queryFn: usersApi.permissions, staleTime: 60 * 60_000, enabled })
}
