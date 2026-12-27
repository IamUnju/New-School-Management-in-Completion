import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import type { ColumnDef } from '@tanstack/react-table'
import { KeyRound, Pencil, Plus, Search, Wand2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select } from '@/components/ui/select'
import { Tabs } from '@/components/ui/tabs'
import { SimpleTable } from '@/components/ui/simple-table'
import { DataTable } from '@/components/tables/DataTable'
import { PageHeader } from '@/components/forms/PageHeader'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { hrApi } from '../api/hrApi'
import { useDepartments, useEmployees, useHrMutation, usePositions } from '../hooks/useHrQueries'
import { EmployeeDialog, EmployeeLoginDialog } from '../components/EmployeeDialogs'
import { EmployeeFileDialog } from '../components/EmployeeFileDialog'
import { LeaveTab } from '../components/LeaveTab'
import { StaffAttendanceTab } from '../components/StaffAttendanceTab'
import { hrRecordsApi } from '../api/hrApi'
import { useHrQuery } from '../hooks/useHrQueries'
import { formatDate } from '@/core/utils/format'
import { EMPLOYMENT_STATUSES, type Employee, type EmploymentStatus, type Position } from '../types'

type Tab = 'staff' | 'attendance' | 'leave' | 'organisation'
const TABS: Tab[] = ['staff', 'attendance', 'leave', 'organisation']

export default function StaffPage() {
  const { t } = useTranslation()
  const [params, setParams] = useSearchParams()
  const requested = params.get('tab') as Tab | null
  const tab: Tab = requested && TABS.includes(requested) ? requested : 'staff'
  useDocumentTitle(t('nav.humanResources'))
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.humanResources')} description={t('hr.intro')} />
      <SchoolRequired>
        <Tabs items={TABS.map((v) => ({ value: v, label: t(`hr.tabs.${v}`) }))}
              value={tab} onChange={(value) => setParams({ tab: value }, { replace: true })} />
        {tab === 'staff' && <><ExpiringContracts /><StaffTab /></>}
        {tab === 'attendance' && <StaffAttendanceTab />}
        {tab === 'leave' && <LeaveTab />}
        {tab === 'organisation' && <OrganisationTab />}
      </SchoolRequired>
    </div>
  )
}

function ExpiringContracts() {
  const { t } = useTranslation()
  const expiring = useHrQuery(['expiring'], hrRecordsApi.expiring)
  if (!expiring.data?.length) {
    return null
  }
  return (
    <section className="grid gap-1 rounded-xl border border-amber-300 bg-amber-50 p-3 text-sm dark:border-amber-700 dark:bg-amber-950/30">
      <h3 className="font-semibold">{t('hr.expiringTitle', { count: expiring.data.length })}</h3>
      <ul className="grid gap-0.5">
        {expiring.data.map((c) => <li key={c.employeeId}>{c.employeeName} · {t(`hr.contract.${c.type}`)} · {formatDate(c.endDate)}</li>)}
      </ul>
    </section>
  )
}

const statusVariant: Record<EmploymentStatus, 'success' | 'secondary' | 'destructive' | 'outline'> = {
  ACTIVE: 'success', ON_LEAVE: 'secondary', SUSPENDED: 'destructive', TERMINATED: 'outline', RETIRED: 'outline',
}

function StaffTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.HR_MANAGE)
  const [q, setQ] = useState('')
  const [teachersOnly, setTeachersOnly] = useState(false)
  const [status, setStatus] = useState<EmploymentStatus | ''>('ACTIVE')
  const [page, setPage] = useState(0)
  const [dialog, setDialog] = useState<{ kind: 'create' } | { kind: 'edit' | 'login' | 'file'; employee: Employee } | null>(null)
  const employees = useEmployees({ q: q.trim() || undefined, teachersOnly, status: status || undefined, page, size: 25 })
  const changeStatus = useHrMutation((v: { id: string; status: EmploymentStatus }) => hrApi.setStatus(v.id, v.status))

  const columns: ColumnDef<Employee, unknown>[] = [
    {
      id: 'name', header: t('students.fields.name'),
      cell: ({ row }) => (
        <span>
          <button type="button" className="block text-left font-medium text-primary hover:underline"
                  onClick={() => setDialog({ kind: 'file', employee: row.original })}>{row.original.fullName}</button>
          <span className="block text-xs text-muted-foreground">{row.original.employeeNumber}</span>
        </span>
      ),
    },
    {
      id: 'role', header: t('hr.fields.position'),
      cell: ({ row }) => (
        <span className="text-sm">
          {row.original.positionName ?? '—'}
          {row.original.teacher && <Badge variant="secondary" className="ml-2">{t('hr.teacher')}</Badge>}
        </span>
      ),
    },
    { id: 'phone', header: t('students.fields.phone'), cell: ({ row }) => row.original.phone ?? '—' },
    {
      id: 'load', header: t('hr.fields.maxPeriods'),
      cell: ({ row }) => row.original.teacher?.maxPeriodsPerWeek ?? '—',
    },
    {
      id: 'status', header: t('students.fields.status'),
      cell: ({ row }) => manage ? (
        <Select aria-label={t('students.fields.status')} className="h-8 min-w-32 text-xs" value={row.original.status}
                onChange={(e) => changeStatus.mutate({ id: row.original.id, status: e.target.value as EmploymentStatus })}>
          {EMPLOYMENT_STATUSES.map((s) => <option key={s} value={s}>{t(`hr.status.${s}`)}</option>)}
        </Select>
      ) : <Badge variant={statusVariant[row.original.status]}>{t(`hr.status.${row.original.status}`)}</Badge>,
    },
    {
      id: 'actions', header: '',
      cell: ({ row }) => manage && (
        <div className="flex justify-end gap-1">
          <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setDialog({ kind: 'edit', employee: row.original })}><Pencil /></Button>
          {!row.original.hasLogin && can(Permissions.USER_MANAGE) && (
            <Button size="icon" variant="ghost" aria-label={t('hr.createLogin')} onClick={() => setDialog({ kind: 'login', employee: row.original })}><KeyRound /></Button>
          )}
        </div>
      ),
    },
  ]

  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap items-end gap-3">
        <div className="grid w-full max-w-sm gap-1">
          <Label htmlFor="hrSearch">{t('students.search')}</Label>
          <div className="relative">
            <Search className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" />
            <Input id="hrSearch" className="pl-9" placeholder={t('hr.searchHint')} value={q} onChange={(e) => { setQ(e.target.value); setPage(0) }} />
          </div>
        </div>
        <div className="grid gap-1">
          <Label htmlFor="hrStatus">{t('students.fields.status')}</Label>
          <Select id="hrStatus" value={status} onChange={(e) => { setStatus(e.target.value as EmploymentStatus | ''); setPage(0) }}>
            <option value="">{t('students.allStatuses')}</option>
            {EMPLOYMENT_STATUSES.map((s) => <option key={s} value={s}>{t(`hr.status.${s}`)}</option>)}
          </Select>
        </div>
        <label className="flex items-center gap-2 pb-2 text-sm">
          <input type="checkbox" className="size-4 accent-primary" checked={teachersOnly} onChange={(e) => { setTeachersOnly(e.target.checked); setPage(0) }} />
          {t('hr.teachersOnly')}
        </label>
        {manage && <Button className="ml-auto" onClick={() => setDialog({ kind: 'create' })}><Plus /> {t('hr.create')}</Button>}
      </div>
      <DataTable columns={columns} page={employees.data} isLoading={employees.isLoading} onPageChange={setPage} />
      {dialog?.kind === 'create' && <EmployeeDialog onClose={() => setDialog(null)} />}
      {dialog?.kind === 'edit' && <EmployeeDialog employee={dialog.employee} onClose={() => setDialog(null)} />}
      {dialog?.kind === 'login' && <EmployeeLoginDialog employee={dialog.employee} onClose={() => setDialog(null)} />}
      {dialog?.kind === 'file' && <EmployeeFileDialog employee={dialog.employee} onClose={() => setDialog(null)} />}
    </div>
  )
}

function OrganisationTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.HR_MANAGE)
  const departments = useDepartments()
  const positions = usePositions()
  const defaults = useHrMutation(() => hrApi.defaultDepartments())
  const [dialog, setDialog] = useState<{ kind: 'department'; id?: string; name: string } | { kind: 'position'; position?: Position } | null>(null)
  return (
    <div className="grid gap-6 lg:grid-cols-2">
      <div className="grid content-start gap-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="font-medium">{t('hr.departments')}</h3>
          {manage && (
            <div className="flex gap-2">
              {departments.data?.length === 0 && (
                <Button size="sm" variant="outline" onClick={() => defaults.mutate(undefined)}><Wand2 /> {t('hr.defaultDepartments')}</Button>
              )}
              <Button size="sm" onClick={() => setDialog({ kind: 'department', name: '' })}><Plus /> {t('hr.addDepartment')}</Button>
            </div>
          )}
        </div>
        <SimpleTable rows={departments.data} loading={departments.isLoading} rowKey={(d) => d.id} empty={t('common.noResults')}
                     columns={[
                       { key: 'name', header: t('students.fields.name'), cell: (d) => d.name },
                       {
                         key: 'a', header: '', className: 'w-14 text-right',
                         cell: (d) => manage && <Button size="icon" variant="ghost" aria-label={t('common.edit')}
                                                        onClick={() => setDialog({ kind: 'department', id: d.id, name: d.name })}><Pencil /></Button>,
                       },
                     ]} />
      </div>
      <div className="grid content-start gap-3">
        <div className="flex items-center justify-between gap-2">
          <h3 className="font-medium">{t('hr.positions')}</h3>
          {manage && <Button size="sm" onClick={() => setDialog({ kind: 'position' })}><Plus /> {t('hr.addPosition')}</Button>}
        </div>
        <SimpleTable rows={positions.data} loading={positions.isLoading} rowKey={(p) => p.id} empty={t('common.noResults')}
                     columns={[
                       { key: 'name', header: t('students.fields.name'), cell: (p) => p.name },
                       { key: 'dept', header: t('hr.fields.department'), cell: (p) => p.departmentName ?? '—' },
                       {
                         key: 'a', header: '', className: 'w-14 text-right',
                         cell: (p) => manage && <Button size="icon" variant="ghost" aria-label={t('common.edit')}
                                                        onClick={() => setDialog({ kind: 'position', position: p })}><Pencil /></Button>,
                       },
                     ]} />
      </div>
      {dialog?.kind === 'department' && <DepartmentDialog id={dialog.id} initial={dialog.name} onClose={() => setDialog(null)} />}
      {dialog?.kind === 'position' && <PositionDialog position={dialog.position} onClose={() => setDialog(null)} />}
    </div>
  )
}

function DepartmentDialog({ id, initial, onClose }: { id?: string; initial: string; onClose: () => void }) {
  const { t } = useTranslation()
  const [name, setName] = useState(initial)
  const save = useHrMutation(() => (id ? hrApi.renameDepartment(id, name.trim()) : hrApi.createDepartment(name.trim())))
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={id ? t('hr.editDepartment') : t('hr.addDepartment')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!name.trim()) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="depName" label={t('students.fields.name')}><Input id="depName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
    </FormDialog>
  )
}

function PositionDialog({ position, onClose }: { position?: Position; onClose: () => void }) {
  const { t } = useTranslation()
  const departments = useDepartments()
  const [name, setName] = useState(position?.name ?? '')
  const [departmentId, setDepartmentId] = useState(position?.departmentId ?? '')
  const save = useHrMutation(() => {
    const body = { name: name.trim(), departmentId: departmentId || undefined }
    return position ? hrApi.updatePosition(position.id, body) : hrApi.createPosition(body)
  })
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={position ? t('hr.editPosition') : t('hr.addPosition')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!name.trim()) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="posName" label={t('students.fields.name')}><Input id="posName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
      <FormField id="posDept" label={t('hr.fields.department')}>
        <Select id="posDept" value={departmentId} onChange={(e) => setDepartmentId(e.target.value)}>
          <option value="">—</option>
          {departments.data?.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
        </Select>
      </FormField>
    </FormDialog>
  )
}
