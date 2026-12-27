import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Save } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { hrRecordsApi } from '../api/hrApi'
import { useHrMutation, useHrQuery } from '../hooks/useHrQueries'
import { STAFF_ATTENDANCE, type AttendanceRegister, type StaffAttendanceStatus } from '../types'

const today = () => new Date().toLocaleDateString('en-CA')

/** Daily staff register (who came, late, absent, on leave) and a summary for a date range. */
export function StaffAttendanceTab() {
  const { t } = useTranslation()
  const [date, setDate] = useState(today())
  const register = useHrQuery(['attendance', date], () => hrRecordsApi.register(date))
  const first = date.slice(0, 8) + '01'
  const summary = useHrQuery(['attendanceSummary', first, date], () => hrRecordsApi.summary(first, date))
  return (
    <div className="grid gap-6">
      <div className="flex flex-wrap items-end gap-3">
        <div className="grid gap-1">
          <Label htmlFor="saDate">{t('hr.attendance.date')}</Label>
          <Input id="saDate" type="date" max={today()} value={date} onChange={(e) => e.target.value && setDate(e.target.value)} />
        </div>
        {register.data && !register.data.workingDay && <Badge variant="outline">{t('hr.attendance.weekend')}</Badge>}
      </div>
      {register.data && <RegisterEditor key={`${date}-${register.dataUpdatedAt}`} register={register.data} />}
      <section className="grid gap-2">
        <h3 className="font-medium">{t('hr.attendance.summary', { from: first, to: date })}</h3>
        <SimpleTable rows={summary.data?.rows} loading={summary.isLoading} rowKey={(r) => r.employeeId} empty={t('common.noResults')}
          columns={[
            { key: 'n', header: t('students.fields.name'), cell: (r) => <span className="font-medium">{r.employeeName}</span> },
            { key: 'p', header: t('hr.attendance.status.PRESENT'), className: 'text-right', cell: (r) => r.present },
            { key: 'l', header: t('hr.attendance.status.LATE'), className: 'text-right', cell: (r) => r.late },
            { key: 'a', header: t('hr.attendance.status.ABSENT'), className: 'text-right', cell: (r) => r.absent },
            { key: 'o', header: t('hr.attendance.status.ON_LEAVE'), className: 'text-right', cell: (r) => r.onLeave },
            { key: 'u', header: t('hr.attendance.unrecorded'), className: 'text-right', cell: (r) => r.unrecorded },
          ]} />
      </section>
    </div>
  )
}

interface RowState { status: StaffAttendanceStatus | ''; checkIn: string; checkOut: string; remarks: string; dirty: boolean }

function RegisterEditor({ register }: { register: AttendanceRegister }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const editable = can(Permissions.HR_ATTENDANCE_MANAGE)
  const [rows, setRows] = useState<Record<string, RowState>>(() => Object.fromEntries(register.rows.map((r) => [r.employeeId, {
    status: r.status ?? '', checkIn: r.checkIn?.slice(0, 5) ?? '', checkOut: r.checkOut?.slice(0, 5) ?? '', remarks: r.remarks ?? '',
    dirty: !r.recorded && Boolean(r.status),
  }])))
  const update = (id: string, patch: Partial<RowState>) => setRows((all) => ({ ...all, [id]: { ...all[id], ...patch, dirty: true } }))
  const save = useHrMutation(() => hrRecordsApi.saveRegister(register.date, register.rows
    .filter((r) => rows[r.employeeId].dirty && rows[r.employeeId].status)
    .map((r) => {
      const row = rows[r.employeeId]
      const away = row.status === 'ABSENT' || row.status === 'ON_LEAVE'
      return { employeeId: r.employeeId, status: row.status as StaffAttendanceStatus, checkIn: away ? undefined : row.checkIn || undefined,
        checkOut: away ? undefined : row.checkOut || undefined, remarks: row.remarks || undefined }
    })), 'hr.attendance.saved')
  const markAll = () => setRows((all) => Object.fromEntries(Object.entries(all).map(([id, r]) => [id, r.status ? r : { ...r, status: 'PRESENT', dirty: true }])))
  const dirty = Object.values(rows).some((r) => r.dirty && r.status)
  return (
    <section className="grid gap-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap gap-1 text-xs">
          {Object.entries(register.counts).map(([k, v]) => <Badge key={k} variant="outline">{t(`hr.attendance.status.${k}`)}: {v}</Badge>)}
        </div>
        {editable && (
          <div className="flex flex-wrap gap-2">
            <Button variant="outline" size="sm" onClick={markAll}>{t('hr.attendance.allPresent')}</Button>
            <Button size="sm" disabled={!dirty || save.isPending} onClick={() => save.mutate(undefined)}><Save /> {t('common.save')}</Button>
          </div>
        )}
      </div>
      <div className="min-w-0 overflow-x-auto rounded-xl border bg-card">
        <table className="w-full text-sm">
          <thead className="border-b bg-muted/40 text-xs text-muted-foreground">
            <tr>
              <th className="px-3 py-2 text-left">{t('students.fields.name')}</th>
              <th className="px-3 py-2 text-left">{t('students.fields.status')}</th>
              <th className="px-3 py-2 text-left">{t('hr.attendance.in')}</th>
              <th className="px-3 py-2 text-left">{t('hr.attendance.out')}</th>
              <th className="hidden px-3 py-2 text-left md:table-cell">{t('hr.notes')}</th>
            </tr>
          </thead>
          <tbody>
            {register.rows.length === 0 && <tr><td colSpan={5} className="px-3 py-6 text-center text-muted-foreground">{t('common.noResults')}</td></tr>}
            {register.rows.map((r) => {
              const row = rows[r.employeeId]
              const away = row.status === 'ABSENT' || row.status === 'ON_LEAVE'
              return (
                <tr key={r.employeeId} className="border-t">
                  <td className="px-3 py-1.5"><span className="font-medium">{r.employeeName}</span>
                    <span className="block text-xs text-muted-foreground">{r.employeeNumber}{r.departmentName ? ` · ${r.departmentName}` : ''}</span>
                    {r.onLeave && <Badge variant="secondary">{t('hr.attendance.onApprovedLeave')}</Badge>}
                  </td>
                  <td className="px-3 py-1.5">
                    <Select aria-label={t('students.fields.status')} className="w-32" value={row.status} disabled={!editable}
                            onChange={(e) => update(r.employeeId, { status: e.target.value as StaffAttendanceStatus })}>
                      <option value="">—</option>
                      {STAFF_ATTENDANCE.map((s) => <option key={s} value={s}>{t(`hr.attendance.status.${s}`)}</option>)}
                    </Select>
                  </td>
                  <td className="px-3 py-1.5"><Input aria-label={t('hr.attendance.in')} className="w-28" type="time" value={row.checkIn} disabled={!editable || away}
                                                     onChange={(e) => update(r.employeeId, { checkIn: e.target.value })} /></td>
                  <td className="px-3 py-1.5"><Input aria-label={t('hr.attendance.out')} className="w-28" type="time" value={row.checkOut} disabled={!editable || away}
                                                     onChange={(e) => update(r.employeeId, { checkOut: e.target.value })} /></td>
                  <td className="hidden px-3 py-1.5 md:table-cell"><Input aria-label={t('hr.notes')} value={row.remarks} disabled={!editable}
                                                                         onChange={(e) => update(r.employeeId, { remarks: e.target.value })} /></td>
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>
    </section>
  )
}
