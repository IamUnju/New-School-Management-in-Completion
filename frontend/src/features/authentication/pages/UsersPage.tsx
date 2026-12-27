import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import type { ColumnDef } from '@tanstack/react-table'
import { KeyRound, Pencil, Plus, Search, ShieldCheck, Trash2, UserCheck, UserX } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Tabs } from '@/components/ui/tabs'
import { Skeleton } from '@/components/ui/skeleton'
import { DataTable } from '@/components/tables/DataTable'
import { PageHeader } from '@/components/forms/PageHeader'
import { ConfirmDialog } from '@/components/dialogs/ConfirmDialog'
import { useAuthStore } from '@/core/auth/authStore'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDateTime } from '@/core/utils/format'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { usersApi } from '../api/authApi'
import { useRoles, useUsers } from '../hooks/useUserQueries'
import { useIdentityMutation } from '../hooks/useIdentityMutation'
import { CreateUserDialog, EditUserDialog, ResetPasswordDialog, UserRolesDialog } from '../components/UserDialogs'
import { RoleDialog } from '../components/RoleDialog'
import type { Role, UserAccount } from '../types'

type Tab = 'users' | 'roles'
type UserAction = { kind: 'edit' | 'roles' | 'password' | 'toggle'; user: UserAccount }

export default function UsersPage() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const [params, setParams] = useSearchParams()
  const tab: Tab = params.get('tab') === 'roles' || !can(Permissions.USER_VIEW, Permissions.USER_MANAGE) ? 'roles' : 'users'
  useDocumentTitle(t('nav.users'))

  const tabs = [
    ...(can(Permissions.USER_VIEW, Permissions.USER_MANAGE) ? [{ value: 'users' as const, label: t('users.tab') }] : []),
    ...(can(Permissions.ROLE_VIEW, Permissions.ROLE_MANAGE) ? [{ value: 'roles' as const, label: t('roles.tab') }] : []),
  ]
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.users')} description={t('users.intro')} />
      <SchoolRequired>
        <Tabs items={tabs} value={tab} onChange={(value) => setParams({ tab: value }, { replace: true })} />
        {tab === 'users' ? <UsersTab /> : <RolesTab />}
      </SchoolRequired>
    </div>
  )
}

function UsersTab() {
  const { t, i18n } = useTranslation()
  const locale = i18n.language === 'en' ? 'en-TZ' : 'sw-TZ'
  const { can } = usePermissions()
  const manage = can(Permissions.USER_MANAGE)
  const me = useAuthStore((state) => state.user?.userId)
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const [creating, setCreating] = useState(false)
  const [action, setAction] = useState<UserAction | null>(null)
  const users = useUsers(q, page)
  const toggle = useIdentityMutation((user: UserAccount) => (user.active ? usersApi.deactivate(user.id) : usersApi.activate(user.id)))

  const columns: ColumnDef<UserAccount, unknown>[] = [
    {
      id: 'name', header: t('users.fields.name'),
      cell: ({ row }) => (
        <div>
          <p className="font-medium">{[row.original.firstName, row.original.lastName].filter(Boolean).join(' ') || row.original.username}</p>
          <p className="text-xs text-muted-foreground">{row.original.username}</p>
        </div>
      ),
    },
    { id: 'contact', header: t('users.fields.contact'), cell: ({ row }) => <span className="text-sm">{row.original.phone ?? row.original.email ?? '—'}</span> },
    {
      id: 'roles', header: t('users.fields.roles'),
      cell: ({ row }) => (
        <div className="flex flex-wrap gap-1">
          {row.original.roles.map((role) => <Badge key={role.id} variant="secondary">{role.name}</Badge>)}
        </div>
      ),
    },
    {
      id: 'status', header: t('users.fields.status'),
      cell: ({ row }) => <Badge variant={row.original.active ? 'success' : 'destructive'}>{row.original.active ? t('users.active') : t('users.inactive')}</Badge>,
    },
    { id: 'lastLogin', header: t('users.fields.lastLogin'), cell: ({ row }) => <span className="text-sm">{formatDateTime(row.original.lastLoginAt, locale)}</span> },
    {
      id: 'actions', header: '',
      cell: ({ row }) => manage && row.original.id !== me && (
        <div className="flex justify-end gap-1">
          <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setAction({ kind: 'edit', user: row.original })}><Pencil /></Button>
          <Button size="icon" variant="ghost" aria-label={t('users.changeRoles')} onClick={() => setAction({ kind: 'roles', user: row.original })}><ShieldCheck /></Button>
          <Button size="icon" variant="ghost" aria-label={t('users.resetPassword')} onClick={() => setAction({ kind: 'password', user: row.original })}><KeyRound /></Button>
          <Button size="icon" variant="ghost" aria-label={row.original.active ? t('users.deactivate') : t('users.activate')}
                  onClick={() => setAction({ kind: 'toggle', user: row.original })}>
            {row.original.active ? <UserX /> : <UserCheck />}
          </Button>
        </div>
      ),
    },
  ]

  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap items-center gap-2">
        <div className="relative w-full max-w-sm">
          <Search className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input className="pl-9" placeholder={t('users.search')} value={q} onChange={(e) => { setQ(e.target.value); setPage(0) }} />
        </div>
        {manage && <Button onClick={() => setCreating(true)}><Plus /> {t('users.create')}</Button>}
      </div>
      <DataTable columns={columns} page={users.data} isLoading={users.isLoading} onPageChange={setPage} />
      {creating && <CreateUserDialog onClose={() => setCreating(false)} />}
      {action?.kind === 'edit' && <EditUserDialog user={action.user} onClose={() => setAction(null)} />}
      {action?.kind === 'roles' && <UserRolesDialog user={action.user} onClose={() => setAction(null)} />}
      {action?.kind === 'password' && <ResetPasswordDialog user={action.user} onClose={() => setAction(null)} />}
      <ConfirmDialog
        open={action?.kind === 'toggle'}
        destructive={action?.user.active}
        title={action?.user.active ? t('users.deactivateTitle', { username: action?.user.username }) : t('users.activateTitle', { username: action?.user.username })}
        description={action?.user.active ? t('users.deactivateBody') : undefined}
        pending={toggle.isPending}
        onOpenChange={(open) => !open && setAction(null)}
        onConfirm={async () => {
          if (action) await toggle.mutateAsync(action.user).catch(() => undefined)
          setAction(null)
        }}
      />
    </div>
  )
}

function RolesTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.ROLE_MANAGE)
  const roles = useRoles()
  const [editing, setEditing] = useState<Role | 'new' | null>(null)
  const [deleting, setDeleting] = useState<Role | null>(null)
  const remove = useIdentityMutation((role: Role) => usersApi.deleteRole(role.id), 'common.deleted')

  if (roles.isLoading) return <Skeleton className="h-48 w-full" />
  return (
    <div className="grid gap-4">
      {manage && (
        <div>
          <Button onClick={() => setEditing('new')}><Plus /> {t('roles.create')}</Button>
        </div>
      )}
      <div className="grid gap-3 md:grid-cols-2">
        {roles.data?.map((role) => (
          <Card key={role.id}>
            <CardHeader className="flex-row items-start justify-between gap-2">
              <div className="grid gap-1">
                <CardTitle className="text-base">{role.name}</CardTitle>
                {role.description && <CardDescription>{role.description}</CardDescription>}
              </div>
              {manage && (
                <div className="flex gap-1">
                  <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setEditing(role)}><Pencil /></Button>
                  <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => setDeleting(role)}><Trash2 /></Button>
                </div>
              )}
            </CardHeader>
            <CardContent>
              <p className="text-sm text-muted-foreground">{t('roles.permissionCount', { count: role.permissionCodes.length })}</p>
            </CardContent>
          </Card>
        ))}
      </div>
      {editing && <RoleDialog role={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} />}
      <ConfirmDialog
        open={Boolean(deleting)}
        destructive
        title={t('roles.deleteTitle', { name: deleting?.name })}
        description={t('roles.deleteBody')}
        confirmLabel={t('common.delete')}
        pending={remove.isPending}
        onOpenChange={(open) => !open && setDeleting(null)}
        onConfirm={async () => {
          if (deleting) await remove.mutateAsync(deleting).catch(() => undefined)
          setDeleting(null)
        }}
      />
    </div>
  )
}
