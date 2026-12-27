import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { useQueryClient } from '@tanstack/react-query'
import type { ColumnDef } from '@tanstack/react-table'
import { LogIn, Plus, Search } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Input } from '@/components/ui/input'
import { DataTable } from '@/components/tables/DataTable'
import { PageHeader } from '@/components/forms/PageHeader'
import { ConfirmDialog } from '@/components/dialogs/ConfirmDialog'
import { useAuthStore } from '@/core/auth/authStore'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { toast } from '@/core/hooks/useToast'
import { problemMessage } from '@/core/api/axiosClient'
import { formatDate } from '@/core/utils/format'
import { platformApi } from '../api/schoolApi'
import { usePlatformSchools } from '../hooks/useSchoolQueries'
import type { School } from '../types'

/** Super Administrator: all schools, register new ones, suspend, and switch into a school. */
export default function PlatformSchoolsPage() {
  const { t, i18n } = useTranslation()
  const locale = i18n.language === 'en' ? 'en-TZ' : 'sw-TZ'
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const selectSchool = useAuthStore((state) => state.selectSchool)
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const [toggling, setToggling] = useState<School | null>(null)
  const [pending, setPending] = useState(false)
  const schools = usePlatformSchools(q, page)
  useDocumentTitle(t('nav.schools'))

  const enter = (school: School) => {
    selectSchool(school.id)
    queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== 'platform' })
    toast.success(t('platform.switched', { name: school.name }))
    navigate('/admin/school')
  }

  const columns: ColumnDef<School, unknown>[] = [
    { header: t('platform.code'), accessorKey: 'code', cell: ({ row }) => <span className="font-mono">{row.original.code}</span> },
    { header: t('platform.name'), accessorKey: 'name' },
    { header: t('platform.created'), accessorKey: 'createdAt', cell: ({ row }) => formatDate(row.original.createdAt, locale) },
    {
      header: t('platform.status'), accessorKey: 'active',
      cell: ({ row }) => (
        <Badge variant={row.original.active ? 'success' : 'destructive'}>
          {row.original.active ? t('platform.active') : t('platform.suspended')}
        </Badge>
      ),
    },
    {
      id: 'actions', header: '',
      cell: ({ row }) => (
        <div className="flex justify-end gap-2">
          <Button size="sm" variant="outline" onClick={() => setToggling(row.original)}>
            {row.original.active ? t('platform.suspend') : t('platform.reactivate')}
          </Button>
          <Button size="sm" onClick={() => enter(row.original)}><LogIn /> {t('platform.enter')}</Button>
        </div>
      ),
    },
  ]

  return (
    <div className="grid gap-6">
      <PageHeader
        title={t('nav.schools')}
        description={t('platform.intro')}
        actions={<Button asChild><Link to="/platform/schools/new"><Plus /> {t('platform.register')}</Link></Button>}
      />
      <div className="relative max-w-sm">
        <Search className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" />
        <Input className="pl-9" placeholder={t('platform.search')} value={q} onChange={(e) => { setQ(e.target.value); setPage(0) }} />
      </div>
      <DataTable columns={columns} page={schools.data} isLoading={schools.isLoading} onPageChange={setPage} />
      <ConfirmDialog
        open={Boolean(toggling)}
        destructive={toggling?.active}
        title={toggling?.active ? t('platform.suspendTitle', { name: toggling?.name }) : t('platform.reactivateTitle', { name: toggling?.name })}
        description={toggling?.active ? t('platform.suspendBody') : undefined}
        pending={pending}
        onOpenChange={(open) => !open && setToggling(null)}
        onConfirm={async () => {
          if (!toggling) return
          setPending(true)
          try {
            await (toggling.active ? platformApi.suspend(toggling.id) : platformApi.reactivate(toggling.id))
            await queryClient.invalidateQueries({ queryKey: ['platform', 'schools'] })
            toast.success(t('common.saved'))
          } catch (error) {
            toast.error(problemMessage(error, t('common.failed')))
          } finally {
            setPending(false)
            setToggling(null)
          }
        }}
      />
    </div>
  )
}
