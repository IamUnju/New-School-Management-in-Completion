import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate, formatMoney } from '@/core/utils/format'
import { payrollApi } from '../api/payrollApi'
import { usePayrollMutation, usePayrollQuery } from '../hooks/usePayrollQueries'
import type { EmployeeSalary } from '../types'

/** Every employee on the payroll with their current salary; open one to change it or add their own components. */
export function SalariesTab() {
  const { t } = useTranslation()
  const list = usePayrollQuery(['employees'], payrollApi.employees)
  const [open, setOpen] = useState<EmployeeSalary | null>(null)
  return (
    <div className="grid gap-3">
      <p className="text-sm text-muted-foreground">{t('payroll.salariesHint')}</p>
      <SimpleTable rows={list.data} loading={list.isLoading} rowKey={(e) => e.employeeId} empty={t('payroll.noEmployees')}
        columns={[
          { key: 'n', header: t('students.fields.name'), cell: (e) => (
            <button type="button" className="text-left font-medium text-primary hover:underline" onClick={() => setOpen(e)}>
              {e.employeeName}<span className="block text-xs font-normal text-muted-foreground">{e.employeeNumber}{e.departmentName ? ` · ${e.departmentName}` : ''}</span>
            </button>
          ) },
          { key: 's', header: t('payroll.structure'), cell: (e) => e.current?.structureName ?? <Badge variant="destructive">{t('payroll.noSalary')}</Badge> },
          { key: 'b', header: t('hr.basicSalary'), className: 'text-right tabular-nums', cell: (e) => (e.current ? formatMoney(e.current.basicSalary) : '—') },
          { key: 'f', header: t('finance.from'), cell: (e) => (e.current ? formatDate(e.current.effectiveFrom) : '—') },
          { key: 'x', header: t('payroll.ownComponents'), className: 'text-right', cell: (e) => e.extraComponents || '—' },
          { key: 'k', header: t('hr.fields.bankAccount'), cell: (e) => (e.bankAccount ? '✓' : <Badge variant="outline">{t('payroll.noAccount')}</Badge>) },
        ]} />
      {open && <EmployeePayrollDialog employee={open} onClose={() => setOpen(null)} />}
    </div>
  )
}

function EmployeePayrollDialog({ employee, onClose }: { employee: EmployeeSalary; onClose: () => void }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.PAYROLL_MANAGE)
  const detail = usePayrollQuery(['employee', employee.employeeId], () => payrollApi.employee(employee.employeeId))
  const structures = usePayrollQuery(['structures'], payrollApi.structures)
  const components = usePayrollQuery(['components'], payrollApi.components)
  const today = new Date().toLocaleDateString('en-CA')
  const [structureId, setStructureId] = useState('')
  const [basic, setBasic] = useState('')
  const [from, setFrom] = useState(today.slice(0, 8) + '01')
  const [componentId, setComponentId] = useState('')
  const [amount, setAmount] = useState('')
  const [cFrom, setCFrom] = useState(today.slice(0, 8) + '01')
  const [cTo, setCTo] = useState('')
  const structure = structureId || structures.data?.find((s) => s.active)?.id || ''
  const assign = usePayrollMutation(() => payrollApi.assign(employee.employeeId, { structureId: structure, basicSalary: Number(basic), effectiveFrom: from }))
  const add = usePayrollMutation(() => payrollApi.addComponent(employee.employeeId, { componentId, amount: amount === '' ? undefined : Number(amount),
    effectiveFrom: cFrom, effectiveTo: cTo || undefined }))
  const end = usePayrollMutation((id: string) => payrollApi.endComponent(employee.employeeId, id, today))
  const own = (components.data ?? []).filter((c) => c.active && c.code !== 'BASIC' && c.calculation !== 'TAX_TABLE')
  return (
    <Dialog open onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="max-h-[90svh] max-w-3xl overflow-y-auto">
        <DialogHeader><DialogTitle>{employee.employeeName} <span className="text-sm font-normal text-muted-foreground">{employee.employeeNumber}</span></DialogTitle></DialogHeader>
        <section className="grid gap-2">
          <h4 className="font-medium">{t('payroll.salaryHistory')}</h4>
          <SimpleTable rows={detail.data?.assignments} loading={detail.isLoading} rowKey={(a) => a.id} empty={t('payroll.noSalary')}
            columns={[
              { key: 's', header: t('payroll.structure'), cell: (a) => a.structureName },
              { key: 'b', header: t('hr.basicSalary'), className: 'text-right tabular-nums', cell: (a) => formatMoney(a.basicSalary) },
              { key: 'd', header: t('hr.period'), cell: (a) => `${formatDate(a.effectiveFrom)} – ${a.effectiveTo ? formatDate(a.effectiveTo) : t('hr.open')}` },
            ]} />
          {manage && (
            <form className="grid gap-2 sm:grid-cols-[1fr_9rem_9rem_auto] sm:items-end" onSubmit={async (e) => {
              e.preventDefault()
              if (!structure || basic === '' || !from) return
              await assign.mutateAsync(undefined)
              setBasic('')
            }}>
              <FormField id="saStructure" label={t('payroll.structure')}>
                <Select id="saStructure" value={structure} onChange={(e) => setStructureId(e.target.value)}>
                  {structures.data?.filter((s) => s.active).map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
                </Select>
              </FormField>
              <FormField id="saBasic" label={t('hr.basicSalary')}><Input id="saBasic" type="number" min="0" value={basic} onChange={(e) => setBasic(e.target.value)} /></FormField>
              <FormField id="saFrom" label={t('finance.from')}><Input id="saFrom" type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></FormField>
              <Button type="submit" disabled={assign.isPending}>{t('payroll.setSalary')}</Button>
            </form>
          )}
          {assign.isError && <p className="text-sm text-destructive">{problemMessage(assign.error, t('common.failed'))}</p>}
        </section>
        <section className="grid gap-2">
          <h4 className="font-medium">{t('payroll.ownComponents')}</h4>
          <p className="text-xs text-muted-foreground">{t('payroll.ownComponentsHint')}</p>
          <SimpleTable rows={detail.data?.components} loading={detail.isLoading} rowKey={(c) => c.id} empty={t('payroll.noOwnComponents')}
            columns={[
              { key: 'n', header: t('payroll.component'), cell: (c) => <span className="font-medium">{c.name}{c.note && <span className="block text-xs font-normal text-muted-foreground">{c.note}</span>}</span> },
              { key: 'a', header: t('payroll.amount'), className: 'text-right tabular-nums', cell: (c) => (c.amount !== undefined && c.amount !== null ? formatMoney(c.amount) : t('payroll.byRate')) },
              { key: 'd', header: t('hr.period'), cell: (c) => `${formatDate(c.effectiveFrom)} – ${c.effectiveTo ? formatDate(c.effectiveTo) : t('hr.open')}` },
              { key: 'x', header: '', className: 'text-right', cell: (c) => manage && c.current && !c.effectiveTo && (
                <Button size="sm" variant="ghost" onClick={() => end.mutate(c.id)}>{t('payroll.endToday')}</Button>
              ) },
            ]} />
          {manage && (
            <form className="grid gap-2 sm:grid-cols-[1fr_8rem_9rem_9rem_auto] sm:items-end" onSubmit={async (e) => {
              e.preventDefault()
              if (!componentId || !cFrom) return
              await add.mutateAsync(undefined)
              setAmount(''); setCTo('')
            }}>
              <FormField id="ecComponent" label={t('payroll.component')}>
                <Select id="ecComponent" value={componentId} onChange={(e) => setComponentId(e.target.value)}>
                  <option value="">—</option>
                  {own.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                </Select>
              </FormField>
              <FormField id="ecAmount" label={t('payroll.amount')}><Input id="ecAmount" type="number" min="0" placeholder={t('payroll.byRate')} value={amount} onChange={(e) => setAmount(e.target.value)} /></FormField>
              <FormField id="ecFrom" label={t('finance.from')}><Input id="ecFrom" type="date" value={cFrom} onChange={(e) => setCFrom(e.target.value)} /></FormField>
              <FormField id="ecTo" label={t('finance.to')}><Input id="ecTo" type="date" value={cTo} onChange={(e) => setCTo(e.target.value)} /></FormField>
              <Button type="submit" disabled={add.isPending}>{t('common.add')}</Button>
            </form>
          )}
          {add.isError && <p className="text-sm text-destructive">{problemMessage(add.error, t('common.failed'))}</p>}
        </section>
      </DialogContent>
    </Dialog>
  )
}
