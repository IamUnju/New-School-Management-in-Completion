import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Check, Pencil, Plus, Wand2, X } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { Textarea } from '@/components/ui/textarea'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate } from '@/core/utils/format'
import { Pager } from '@/features/finance/components/FinanceUi'
import { hrRecordsApi } from '../api/hrApi'
import { useEmployees, useHrMutation, useHrQuery } from '../hooks/useHrQueries'
import type { LeaveRequest, LeaveStatus, LeaveType } from '../types'

const STATUS_VARIANT: Record<LeaveStatus, 'secondary' | 'success' | 'destructive' | 'outline'> = {
  PENDING: 'secondary', APPROVED: 'success', REJECTED: 'destructive', CANCELLED: 'outline',
}

export function LeaveStatusBadge({ status }: { status: LeaveStatus }) {
  const { t } = useTranslation()
  return <Badge variant={STATUS_VARIANT[status]}>{t(`hr.leave.status.${status}`)}</Badge>
}

/** Leave requests (approve / reject), recording leave for an employee, and leave types. */
export function LeaveTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const [status, setStatus] = useState<LeaveStatus | ''>('PENDING')
  const [page, setPage] = useState(0)
  const [recording, setRecording] = useState(false)
  const [deciding, setDeciding] = useState<{ request: LeaveRequest; approve: boolean } | null>(null)
  const requests = useHrQuery(['leaveRequests', status, page], () => hrRecordsApi.leaveRequests({ status: status || undefined, page, size: 20 }))
  const approver = can(Permissions.HR_LEAVE_APPROVE)
  return (
    <div className="grid gap-6">
      <section className="grid gap-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <Select aria-label={t('students.fields.status')} className="w-44" value={status} onChange={(e) => { setStatus(e.target.value as LeaveStatus | ''); setPage(0) }}>
            <option value="">{t('students.allStatuses')}</option>
            {(['PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'] as const).map((s) => <option key={s} value={s}>{t(`hr.leave.status.${s}`)}</option>)}
          </Select>
          {can(Permissions.HR_MANAGE) && <Button onClick={() => setRecording(true)}><Plus /> {t('hr.leave.record')}</Button>}
        </div>
        <SimpleTable rows={requests.data?.content} loading={requests.isLoading} rowKey={(r) => r.id} empty={t('hr.leave.none')}
          columns={[
            { key: 'e', header: t('students.fields.name'), cell: (r) => <span className="font-medium">{r.employeeName}<span className="block text-xs font-normal text-muted-foreground">{r.employeeNumber}</span></span> },
            { key: 't', header: t('hr.leave.type'), cell: (r) => <span>{r.leaveTypeName}{!r.paid && <Badge variant="outline" className="ml-1">{t('hr.leave.unpaid')}</Badge>}</span> },
            { key: 'd', header: t('hr.period'), cell: (r) => <span className="whitespace-nowrap">{formatDate(r.startDate)} – {formatDate(r.endDate)}<span className="block text-xs text-muted-foreground">{t('hr.leave.days', { count: r.days })}</span></span> },
            { key: 'r', header: t('finance.reason'), cell: (r) => <span className="text-sm">{r.reason ?? '—'}{r.decisionNote && <span className="block text-xs text-muted-foreground">{r.decisionNote}</span>}</span> },
            { key: 's', header: t('students.fields.status'), cell: (r) => <LeaveStatusBadge status={r.status} /> },
            { key: 'a', header: '', className: 'text-right', cell: (r) => approver && r.status === 'PENDING' && !r.ownRequest && (
              <span className="flex justify-end gap-1">
                <Button size="sm" onClick={() => setDeciding({ request: r, approve: true })}><Check /> {t('hr.leave.approve')}</Button>
                <Button size="sm" variant="ghost" onClick={() => setDeciding({ request: r, approve: false })}><X /> {t('hr.leave.reject')}</Button>
              </span>
            ) },
          ]} />
        {requests.data && <Pager page={page} totalPages={requests.data.totalPages} total={requests.data.totalElements} onChange={setPage} />}
      </section>
      <LeaveTypes />
      {recording && <LeaveRequestDialog onClose={() => setRecording(false)} chooseEmployee />}
      {deciding && <DecisionDialog request={deciding.request} approve={deciding.approve} onClose={() => setDeciding(null)} />}
    </div>
  )
}

function DecisionDialog({ request, approve, onClose }: { request: LeaveRequest; approve: boolean; onClose: () => void }) {
  const { t } = useTranslation()
  const [note, setNote] = useState('')
  const decide = useHrMutation(() => (approve ? hrRecordsApi.approveLeave(request.id, note.trim() || undefined)
    : hrRecordsApi.rejectLeave(request.id, note.trim())), approve ? 'hr.leave.approved' : 'hr.leave.rejected')
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={approve ? t('hr.leave.approve') : t('hr.leave.reject')}
                description={`${request.employeeName} · ${request.leaveTypeName} · ${t('hr.leave.days', { count: request.days })}`}
                submitLabel={approve ? t('hr.leave.approve') : t('hr.leave.reject')} pending={decide.isPending}
                error={decide.isError ? problemMessage(decide.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!approve && !note.trim()) return; await decide.mutateAsync(undefined); onClose() }}>
      <FormField id="lvNote" label={approve ? t('hr.leave.noteOptional') : t('finance.reason')}>
        <Textarea id="lvNote" rows={2} value={note} onChange={(e) => setNote(e.target.value)} />
      </FormField>
    </FormDialog>
  )
}

/** Request leave: for yourself, or (HR) for a chosen employee. */
export function LeaveRequestDialog({ onClose, chooseEmployee }: { onClose: () => void; chooseEmployee?: boolean }) {
  const { t } = useTranslation()
  const types = useHrQuery(['leaveTypes'], hrRecordsApi.leaveTypes)
  const employees = useEmployees({ status: 'ACTIVE', size: 200 }, Boolean(chooseEmployee))
  const [employeeId, setEmployeeId] = useState('')
  const [typeId, setTypeId] = useState('')
  const [start, setStart] = useState('')
  const [end, setEnd] = useState('')
  const [reason, setReason] = useState('')
  const type = typeId || types.data?.find((x) => x.active)?.id || ''
  const save = useHrMutation(() => hrRecordsApi.requestLeave({ employeeId: chooseEmployee ? employeeId : undefined, leaveTypeId: type,
    startDate: start, endDate: end || start, reason: reason.trim() || undefined }), 'hr.leave.requested')
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={chooseEmployee ? t('hr.leave.record') : t('hr.leave.request')}
                description={t('hr.leave.requestHint')} pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!type || !start || (chooseEmployee && !employeeId)) return; await save.mutateAsync(undefined); onClose() }}>
      {chooseEmployee && (
        <FormField id="lvEmployee" label={t('hr.leave.employee')}>
          <Select id="lvEmployee" value={employeeId} onChange={(e) => setEmployeeId(e.target.value)}>
            <option value="">—</option>
            {employees.data?.content.map((x) => <option key={x.id} value={x.id}>{x.fullName} ({x.employeeNumber})</option>)}
          </Select>
        </FormField>
      )}
      <FormField id="lvType" label={t('hr.leave.type')}>
        <Select id="lvType" value={type} onChange={(e) => setTypeId(e.target.value)}>
          {types.data?.filter((x) => x.active).map((x) => <option key={x.id} value={x.id}>{x.name}{x.paid ? '' : ` (${t('hr.leave.unpaid')})`}</option>)}
        </Select>
      </FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="lvStart" label={t('hr.leave.firstDay')}><Input id="lvStart" type="date" value={start} onChange={(e) => setStart(e.target.value)} /></FormField>
        <FormField id="lvEnd" label={t('hr.leave.lastDay')}><Input id="lvEnd" type="date" min={start} value={end} onChange={(e) => setEnd(e.target.value)} /></FormField>
      </div>
      <FormField id="lvReason" label={t('finance.reason')}><Textarea id="lvReason" rows={2} value={reason} onChange={(e) => setReason(e.target.value)} /></FormField>
    </FormDialog>
  )
}

function LeaveTypes() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.HR_MANAGE)
  const types = useHrQuery(['leaveTypes'], hrRecordsApi.leaveTypes)
  const defaults = useHrMutation(() => hrRecordsApi.leaveDefaults())
  const [dialog, setDialog] = useState<LeaveType | 'add' | null>(null)
  return (
    <section className="grid gap-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="font-medium">{t('hr.leave.types')}</h3>
        {manage && (
          <div className="flex flex-wrap gap-2">
            <Button size="sm" variant="outline" onClick={() => defaults.mutate(undefined)}><Wand2 /> {t('hr.leave.defaults')}</Button>
            <Button size="sm" onClick={() => setDialog('add')}><Plus /> {t('hr.leave.addType')}</Button>
          </div>
        )}
      </div>
      <SimpleTable rows={types.data} loading={types.isLoading} rowKey={(x) => x.id} empty={t('hr.leave.noTypes')}
        columns={[
          { key: 'n', header: t('students.fields.name'), cell: (x) => <span className="font-medium">{x.name}</span> },
          { key: 'd', header: t('hr.leave.entitlement'), className: 'text-right', cell: (x) => x.annualDays },
          { key: 'p', header: t('hr.leave.pay'), cell: (x) => (x.paid ? t('hr.leave.paid') : t('hr.leave.unpaid')) },
          { key: 's', header: t('students.fields.status'), cell: (x) => (x.active ? t('hr.leave.active') : t('hr.leave.inactive')) },
          { key: 'a', header: '', className: 'text-right', cell: (x) => manage && <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setDialog(x)}><Pencil /></Button> },
        ]} />
      {dialog && <LeaveTypeDialog type={dialog === 'add' ? undefined : dialog} onClose={() => setDialog(null)} />}
    </section>
  )
}

function LeaveTypeDialog({ type, onClose }: { type?: LeaveType; onClose: () => void }) {
  const { t } = useTranslation()
  const [name, setName] = useState(type?.name ?? '')
  const [days, setDays] = useState(String(type?.annualDays ?? 0))
  const [paid, setPaid] = useState(type?.paid ?? true)
  const [active, setActive] = useState(type?.active ?? true)
  const save = useHrMutation(() => {
    const body = { name: name.trim(), annualDays: Number(days), paid, active }
    return type ? hrRecordsApi.updateLeaveType(type.id, body) : hrRecordsApi.createLeaveType(body)
  })
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={type ? t('hr.leave.editType') : t('hr.leave.addType')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!name.trim()) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="ltName" label={t('students.fields.name')}><Input id="ltName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
      <FormField id="ltDays" label={t('hr.leave.entitlement')} hint={t('hr.leave.workingDaysHint')}>
        <Input id="ltDays" type="number" min="0" max="366" value={days} onChange={(e) => setDays(e.target.value)} />
      </FormField>
      <label className="flex items-center gap-2 text-sm"><input type="checkbox" className="size-4 accent-primary" checked={paid} onChange={(e) => setPaid(e.target.checked)} /> {t('hr.leave.paidHint')}</label>
      <label className="flex items-center gap-2 text-sm"><input type="checkbox" className="size-4 accent-primary" checked={active} onChange={(e) => setActive(e.target.checked)} /> {t('hr.leave.active')}</label>
    </FormDialog>
  )
}
