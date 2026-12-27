import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { CheckCircle2, Lock, Plus, Save } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { Skeleton } from '@/components/ui/skeleton'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { useAcademicYears, useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { accountingApi } from '../api/accountingApi'
import { useAccountingMutation, useAccounts } from '../hooks/useAccountingQueries'
import type { Budget } from '../types'
import { money, ReportView, SectionCard } from './AccountingUi'

const STATUS_VARIANT: Record<Budget['status'], 'secondary' | 'success' | 'outline'> = { DRAFT: 'secondary', APPROVED: 'success', CLOSED: 'outline' }

/** Yearly budgets per income/expense account, and how actual postings compare. */
export function BudgetsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const school = useSchoolKey()
  const budgets = useQuery({ queryKey: ['accounting', school, 'budgets'], queryFn: accountingApi.budgets, enabled: school !== 'none' })
  const [selected, setSelected] = useState<string>()
  const [creating, setCreating] = useState(false)
  const current = selected ?? budgets.data?.[0]?.id
  return (
    <div className="grid gap-4">
      <SectionCard title={t('accounting.budgets.title')} actions={can(Permissions.ACCOUNTING_BUDGET_MANAGE) &&
        <Button size="sm" onClick={() => setCreating(true)}><Plus /> {t('accounting.budgets.new')}</Button>}>
        <SimpleTable rows={budgets.data} loading={budgets.isLoading} rowKey={(b) => b.id} empty={t('accounting.budgets.empty')} columns={[
          { key: 'name', header: t('accounting.budgets.budget'), cell: (b) => (
            <button type="button" onClick={() => setSelected(b.id)}
                    className={`text-left font-medium hover:underline ${b.id === current ? 'text-primary-strong' : ''}`}>
              {b.name}<span className="block text-xs font-normal text-muted-foreground">{b.academicYearName}</span>
            </button>
          ) },
          { key: 'total', header: t('accounting.amount'), className: 'text-right', cell: (b) => <span className="tabular-nums">{money(b.total)}</span> },
          { key: 'status', header: t('finance.status'), cell: (b) => <Badge variant={STATUS_VARIANT[b.status]}>{t(`accounting.budgetStatus.${b.status}`)}</Badge> },
        ]} />
      </SectionCard>
      {current && <BudgetDetail key={current} id={current} />}
      {creating && <CreateBudgetDialog onClose={() => setCreating(false)} onCreated={setSelected} />}
    </div>
  )
}

function CreateBudgetDialog({ onClose, onCreated }: { onClose: () => void; onCreated: (id: string) => void }) {
  const { t } = useTranslation()
  const years = useAcademicYears()
  const [chosenYear, setAcademicYearId] = useState('')
  const [name, setName] = useState('')
  const academicYearId = chosenYear || (years.data?.find((y) => y.current)?.id ?? years.data?.[0]?.id ?? '')
  const save = useAccountingMutation(() => accountingApi.createBudget({ academicYearId, name: name.trim() }), 'accounting.budgets.created')
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('accounting.budgets.new')} description={t('accounting.budgets.newHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!academicYearId || !name.trim()) return; const b = await save.mutateAsync(undefined); onCreated(b.id); onClose() }}>
      <FormField id="bgYear" label={t('accounting.budgets.year')}>
        <Select id="bgYear" value={academicYearId} onChange={(e) => setAcademicYearId(e.target.value)} required>
          <option value="">{t('common.choose')}</option>
          {years.data?.map((y) => <option key={y.id} value={y.id}>{y.name}</option>)}
        </Select>
      </FormField>
      <FormField id="bgName" label={t('accounting.budgets.name')}><Input id="bgName" value={name} onChange={(e) => setName(e.target.value)} required maxLength={150} /></FormField>
    </FormDialog>
  )
}

function BudgetDetail({ id }: { id: string }) {
  const school = useSchoolKey()
  const budget = useQuery({ queryKey: ['accounting', school, 'budget', id], queryFn: () => accountingApi.budget(id) })
  if (budget.isLoading || !budget.data) return <Skeleton className="h-64" />
  // Re-mount the editor whenever the saved budget changes so its draft starts from the stored lines.
  return <BudgetEditor key={`${budget.data.id}-${budget.data.status}-${budget.data.total}-${budget.data.name}`} budget={budget.data} />
}

function BudgetEditor({ budget: b }: { budget: Budget }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const school = useSchoolKey()
  const id = b.id
  const accounts = useAccounts()
  const [name, setName] = useState(b.name)
  const [amounts, setAmounts] = useState<Record<string, string>>(() => Object.fromEntries(b.lines.map((l) => [l.accountId, String(Number(l.amount))])))
  const [notes, setNotes] = useState<Record<string, string>>(() => Object.fromEntries(b.lines.map((l) => [l.accountId, l.notes ?? ''])))
  const report = useQuery({
    queryKey: ['accounting', school, 'report', 'bva', id],
    queryFn: () => accountingApi.report({ code: 'BUDGET_VS_ACTUAL', budgetId: id }),
    enabled: b.status !== 'DRAFT',
  })
  const save = useAccountingMutation(() => accountingApi.updateBudget(id, {
    name: name.trim(),
    lines: Object.entries(amounts).filter(([, v]) => Number(v) > 0).map(([accountId, v]) => ({ accountId, amount: Number(v), notes: notes[accountId] || undefined })),
  }))
  const approve = useAccountingMutation(() => accountingApi.approveBudget(id), 'accounting.budgets.approved')
  const close = useAccountingMutation(() => accountingApi.closeBudget(id), 'accounting.budgets.closed')
  const editable = b.status === 'DRAFT' && can(Permissions.ACCOUNTING_BUDGET_MANAGE)
  const budgetAccounts = (accounts.data ?? []).filter((a) => a.active && (a.type === 'INCOME' || a.type === 'EXPENSE'))
  const total = (type: 'INCOME' | 'EXPENSE') => budgetAccounts.filter((a) => a.type === type).reduce((s, a) => s + (Number(amounts[a.id]) || 0), 0)
  return (
    <SectionCard title={`${b.name} · ${b.academicYearName ?? ''}`} actions={can(Permissions.ACCOUNTING_BUDGET_MANAGE) && (
      <>
        {editable && <Button size="sm" variant="outline" disabled={save.isPending} onClick={() => save.mutate(undefined)}><Save /> {t('common.save')}</Button>}
        {b.status === 'DRAFT' && <Button size="sm" disabled={approve.isPending} onClick={() => approve.mutate(undefined)}><CheckCircle2 /> {t('accounting.budgets.approve')}</Button>}
        {b.status === 'APPROVED' && <Button size="sm" variant="outline" disabled={close.isPending} onClick={() => close.mutate(undefined)}><Lock /> {t('accounting.budgets.close')}</Button>}
      </>
    )}>
      {b.approvedByName && <p className="text-sm text-muted-foreground">{t('accounting.budgets.approvedBy', { name: b.approvedByName })}</p>}
      {editable ? (
        <div className="grid gap-4">
          <FormField id="bdName" label={t('accounting.budgets.name')}><Input id="bdName" className="max-w-md" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
          {(['INCOME', 'EXPENSE'] as const).map((type) => (
            <div key={type} className="grid gap-2">
              <h3 className="flex justify-between text-sm font-semibold">
                <span>{t(`accounting.accountTypes.${type}`)}</span><span className="tabular-nums">{money(total(type))}</span>
              </h3>
              <div className="min-w-0 overflow-x-auto rounded-xl border">
                <table className="w-full text-sm">
                  <tbody>
                    {budgetAccounts.filter((a) => a.type === type).map((a) => (
                      <tr key={a.id} className="border-b last:border-0">
                        <td className="px-3 py-2"><span className="font-mono text-xs text-muted-foreground">{a.code}</span> {a.name}</td>
                        <td className="w-40 px-3 py-1">
                          <Input aria-label={`${a.name} ${t('accounting.amount')}`} inputMode="decimal" className="text-right" value={amounts[a.id] ?? ''}
                                 onChange={(e) => setAmounts((m) => ({ ...m, [a.id]: e.target.value }))} />
                        </td>
                        <td className="hidden w-56 px-3 py-1 md:table-cell">
                          <Input aria-label={`${a.name} ${t('accounting.budgets.notes')}`} placeholder={t('accounting.budgets.notes')} value={notes[a.id] ?? ''}
                                 onChange={(e) => setNotes((m) => ({ ...m, [a.id]: e.target.value }))} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          ))}
          <p className="text-right text-sm font-semibold">{t('accounting.budgets.plannedSurplus')}: <span className="tabular-nums">{money(total('INCOME') - total('EXPENSE'))}</span></p>
        </div>
      ) : b.status === 'DRAFT' ? (
        <SimpleTable rows={b.lines} rowKey={(l) => l.accountId} empty={t('accounting.budgets.noLines')} columns={[
          { key: 'acc', header: t('accounting.account'), cell: (l) => <span><span className="font-mono text-xs text-muted-foreground">{l.accountCode}</span> {l.accountName}</span> },
          { key: 'amt', header: t('accounting.amount'), className: 'text-right', cell: (l) => money(l.amount) },
        ]} />
      ) : report.data ? <ReportView report={report.data} /> : <Skeleton className="h-48" />}
    </SectionCard>
  )
}
