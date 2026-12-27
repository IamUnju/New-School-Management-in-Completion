import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Ban, Check, HandCoins, Plus, Receipt, X } from 'lucide-react'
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
import { formatDate, todayIso } from '@/core/utils/format'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { Pager } from '@/features/finance/components/FinanceUi'
import { accountingApi } from '../api/accountingApi'
import { useAccountingMutation, useCategories } from '../hooks/useAccountingQueries'
import type { CashAccount, Expense, ExpenseRequest, ExpenseRequestStatus } from '../types'
import { money, RequestStatusBadge, SectionCard } from './AccountingUi'
import { CASH_ACCOUNTS } from './IncomeTab'

/** Expense flow: request → approval → expense record → payment(s); each payment posts a journal. */
export function ExpensesTab() {
  return (
    <div className="grid gap-4">
      <RequestsSection />
      <ExpensesSection />
    </div>
  )
}

function RequestsSection() {
  const { t } = useTranslation()
  const { can, user } = usePermissions()
  const school = useSchoolKey()
  const seesAll = can(Permissions.ACCOUNTING_VIEW, Permissions.ACCOUNTING_EXPENSE_APPROVE)
  const approver = can(Permissions.ACCOUNTING_EXPENSE_APPROVE)
  const [status, setStatus] = useState<ExpenseRequestStatus | ''>('PENDING')
  const [page, setPage] = useState(0)
  const [requesting, setRequesting] = useState(false)
  const [deciding, setDeciding] = useState<{ request: ExpenseRequest; approve: boolean } | null>(null)
  const [recording, setRecording] = useState<ExpenseRequest | null>(null)
  const requests = useQuery({
    queryKey: ['accounting', school, 'expense-requests', status, page, seesAll],
    queryFn: () => accountingApi.expenseRequests({ status: status || undefined, mine: seesAll ? undefined : true, page, size: 20 }),
    enabled: school !== 'none', placeholderData: keepPreviousData,
  })
  const cancel = useAccountingMutation((id: string) => accountingApi.cancelExpense(id), 'accounting.expenses.cancelled')
  return (
    <SectionCard title={t('accounting.expenses.requests')} actions={can(Permissions.ACCOUNTING_EXPENSE_REQUEST) &&
      <Button size="sm" onClick={() => setRequesting(true)}><Plus /> {t('accounting.expenses.request')}</Button>}>
      <Select aria-label={t('finance.status')} className="w-48" value={status} onChange={(e) => { setStatus(e.target.value as ExpenseRequestStatus | ''); setPage(0) }}>
        <option value="">{t('finance.allStatuses')}</option>
        {(['PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'] as const).map((s) => <option key={s} value={s}>{t(`accounting.requestStatus.${s}`)}</option>)}
      </Select>
      <SimpleTable rows={requests.data?.content} loading={requests.isLoading} rowKey={(r) => r.id} empty={t('accounting.expenses.noRequests')} columns={[
        { key: 'date', header: t('accounting.date'), className: 'whitespace-nowrap', cell: (r) => formatDate(r.createdAt) },
        { key: 'purpose', header: t('accounting.expenses.purpose'), cell: (r) => (
          <span>
            <span className="font-medium">{r.purpose}</span>
            <span className="block text-xs text-muted-foreground">
              {r.requestedByName}{r.categoryName ? ` · ${r.categoryName}` : ''}{r.neededBy ? ` · ${t('accounting.expenses.neededBy')} ${formatDate(r.neededBy)}` : ''}
            </span>
            {r.decisionNote && <span className="block text-xs text-muted-foreground">“{r.decisionNote}” — {r.decidedByName}</span>}
          </span>
        ) },
        { key: 'amount', header: t('accounting.amount'), className: 'text-right', cell: (r) => <span className="font-semibold tabular-nums">{money(r.amount)}</span> },
        { key: 'status', header: t('finance.status'), cell: (r) => (
          <span className="grid gap-1">
            <RequestStatusBadge status={r.status} />
            {r.status === 'PENDING' && r.waitingForRole && <span className="text-xs text-muted-foreground">{t('approvals.waitingFor', { role: r.waitingForRole })}</span>}
            {r.recorded && <Badge variant="outline">{t('accounting.expenses.recorded')}</Badge>}
          </span>
        ) },
        { key: 'actions', header: '', className: 'text-right', cell: (r) => (
          <div className="flex flex-wrap justify-end gap-1">
            {r.status === 'PENDING' && approver && r.requestedBy !== user?.userId && (
              <>
                <Button size="sm" variant="outline" onClick={() => setDeciding({ request: r, approve: true })}><Check /> {t('approvals.approve')}</Button>
                <Button size="sm" variant="ghost" onClick={() => setDeciding({ request: r, approve: false })}><X /> {t('approvals.reject')}</Button>
              </>
            )}
            {r.status === 'PENDING' && r.requestedBy === user?.userId && (
              <Button size="sm" variant="ghost" disabled={cancel.isPending} onClick={() => cancel.mutate(r.id)}><Ban /> {t('accounting.expenses.cancel')}</Button>
            )}
            {r.status === 'APPROVED' && !r.recorded && approver && (
              <Button size="sm" onClick={() => setRecording(r)}><Receipt /> {t('accounting.expenses.recordExpense')}</Button>
            )}
          </div>
        ) },
      ]} />
      {requests.data && <Pager page={page} totalPages={requests.data.totalPages} total={requests.data.totalElements} onChange={setPage} />}
      {requesting && <RequestDialog onClose={() => setRequesting(false)} />}
      {deciding && <DecideDialog request={deciding.request} approve={deciding.approve} onClose={() => setDeciding(null)} />}
      {recording && <RecordDialog request={recording} onClose={() => setRecording(null)} />}
    </SectionCard>
  )
}

function RequestDialog({ onClose }: { onClose: () => void }) {
  const { t } = useTranslation()
  const categories = useCategories()
  const [amount, setAmount] = useState('')
  const [purpose, setPurpose] = useState('')
  const [categoryId, setCategoryId] = useState('')
  const [neededBy, setNeededBy] = useState('')
  const save = useAccountingMutation(() => accountingApi.requestExpense({
    amount: Number(amount), purpose: purpose.trim(), categoryId: categoryId || undefined, neededBy: neededBy || undefined,
  }), 'accounting.expenses.requested')
  const valid = Number(amount) > 0 && purpose.trim().length > 0
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('accounting.expenses.request')} description={t('accounting.expenses.requestHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="erAmount" label={t('accounting.amount')}><Input id="erAmount" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} required /></FormField>
        <FormField id="erNeeded" label={t('accounting.expenses.neededBy')}><Input id="erNeeded" type="date" value={neededBy} onChange={(e) => setNeededBy(e.target.value)} /></FormField>
        <FormField id="erCat" label={t('accounting.category')} className="sm:col-span-2">
          <Select id="erCat" value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
            <option value="">{t('common.choose')}</option>
            {categories.data?.expense.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </Select>
        </FormField>
        <FormField id="erPurpose" label={t('accounting.expenses.purpose')} className="sm:col-span-2">
          <Textarea id="erPurpose" rows={3} maxLength={2000} value={purpose} onChange={(e) => setPurpose(e.target.value)} required />
        </FormField>
      </div>
    </FormDialog>
  )
}

function DecideDialog({ request, approve, onClose }: { request: ExpenseRequest; approve: boolean; onClose: () => void }) {
  const { t } = useTranslation()
  const [note, setNote] = useState('')
  const decide = useAccountingMutation(() => (approve
    ? accountingApi.approveExpense(request.id, note.trim() || undefined)
    : accountingApi.rejectExpense(request.id, note.trim() || undefined)), approve ? 'approvals.approved' : 'approvals.rejected')
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={approve ? t('approvals.approve') : t('approvals.reject')}
                description={`${request.purpose} · ${money(request.amount)}`} pending={decide.isPending}
                error={decide.isError ? problemMessage(decide.error, t('common.failed')) : null}
                submitLabel={approve ? t('approvals.approve') : t('approvals.reject')}
                onSubmit={async (e) => { e.preventDefault(); await decide.mutateAsync(undefined); onClose() }}>
      <FormField id="edNote" label={t('approvals.commentOptional')}>
        <Textarea id="edNote" rows={3} maxLength={1000} value={note} onChange={(e) => setNote(e.target.value)} />
      </FormField>
    </FormDialog>
  )
}

function RecordDialog({ request, onClose }: { request: ExpenseRequest; onClose: () => void }) {
  const { t } = useTranslation()
  const categories = useCategories()
  const [categoryId, setCategoryId] = useState(request.categoryId ?? '')
  const [amount, setAmount] = useState(String(request.amount))
  const [date, setDate] = useState(todayIso())
  const [supplier, setSupplier] = useState('')
  const [description, setDescription] = useState(request.purpose)
  const save = useAccountingMutation(() => accountingApi.recordExpense({
    requestId: request.id, categoryId, amount: Number(amount), date, supplier: supplier || undefined, description: description || undefined,
  }), 'accounting.expenses.recordedToast')
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('accounting.expenses.recordExpense')} description={t('accounting.expenses.recordHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!categoryId || !(Number(amount) > 0)) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="rcCat" label={t('accounting.category')}>
          <Select id="rcCat" value={categoryId} onChange={(e) => setCategoryId(e.target.value)} required>
            <option value="">{t('common.choose')}</option>
            {categories.data?.expense.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </Select>
        </FormField>
        <FormField id="rcAmount" label={t('accounting.amount')} hint={t('accounting.expenses.approvedAmount', { amount: money(request.amount) })}>
          <Input id="rcAmount" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} required />
        </FormField>
        <FormField id="rcDate" label={t('accounting.date')}><Input id="rcDate" type="date" value={date} onChange={(e) => setDate(e.target.value)} /></FormField>
        <FormField id="rcSupplier" label={t('accounting.expenses.supplier')}><Input id="rcSupplier" value={supplier} onChange={(e) => setSupplier(e.target.value)} /></FormField>
        <FormField id="rcDesc" label={t('accounting.description')} className="sm:col-span-2">
          <Input id="rcDesc" value={description} onChange={(e) => setDescription(e.target.value)} />
        </FormField>
      </div>
    </FormDialog>
  )
}

const EXPENSE_VARIANT: Record<Expense['status'], 'secondary' | 'success' | 'default'> = { UNPAID: 'secondary', PARTIALLY_PAID: 'default', PAID: 'success' }

function ExpensesSection() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const school = useSchoolKey()
  const canSee = can(Permissions.ACCOUNTING_VIEW, Permissions.ACCOUNTING_EXPENSE_APPROVE)
  const [categoryId, setCategoryId] = useState('')
  const [page, setPage] = useState(0)
  const [paying, setPaying] = useState<Expense | null>(null)
  const categories = useCategories()
  const expenses = useQuery({
    queryKey: ['accounting', school, 'expenses', categoryId, page],
    queryFn: () => accountingApi.expenses({ categoryId: categoryId || undefined, page, size: 20 }),
    enabled: school !== 'none' && canSee, placeholderData: keepPreviousData,
  })
  if (!canSee) return null
  return (
    <SectionCard title={t('accounting.expenses.title')}>
      <Select aria-label={t('accounting.category')} className="w-56" value={categoryId} onChange={(e) => { setCategoryId(e.target.value); setPage(0) }}>
        <option value="">{t('accounting.allCategories')}</option>
        {categories.data?.expense.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
      </Select>
      <SimpleTable rows={expenses.data?.content} loading={expenses.isLoading} rowKey={(x) => x.id} empty={t('accounting.expenses.empty')} columns={[
        { key: 'date', header: t('accounting.date'), className: 'whitespace-nowrap', cell: (x) => formatDate(x.date) },
        { key: 'what', header: t('accounting.description'), cell: (x) => (
          <span>
            <span className="font-medium">{x.description ?? x.categoryName}</span>
            <span className="block text-xs text-muted-foreground">{x.categoryName}{x.supplier ? ` · ${x.supplier}` : ''}</span>
            {x.payments.length > 0 && (
              <span className="block text-xs text-muted-foreground">
                {x.payments.map((p) => `${formatDate(p.date)} ${money(p.amount)} (${t(`accounting.cashAccounts.${p.paidFrom}`)}${p.journalReference ? ` · ${p.journalReference}` : ''})`).join('; ')}
              </span>
            )}
          </span>
        ) },
        { key: 'amount', header: t('accounting.amount'), className: 'text-right', cell: (x) => <span className="tabular-nums">{money(x.amount)}</span> },
        { key: 'balance', header: t('accounting.expenses.toPay'), className: 'text-right', cell: (x) => <span className="font-semibold tabular-nums">{money(x.balance)}</span> },
        { key: 'status', header: t('finance.status'), cell: (x) => <Badge variant={EXPENSE_VARIANT[x.status]}>{t(`accounting.expenseStatus.${x.status}`)}</Badge> },
        { key: 'pay', header: '', className: 'text-right', cell: (x) => x.status !== 'PAID' && can(Permissions.ACCOUNTING_EXPENSE_APPROVE) && (
          <Button size="sm" variant="outline" onClick={() => setPaying(x)}><HandCoins /> {t('accounting.expenses.pay')}</Button>
        ) },
      ]} />
      {expenses.data && <Pager page={page} totalPages={expenses.data.totalPages} total={expenses.data.totalElements} onChange={setPage} />}
      {paying && <PayDialog expense={paying} onClose={() => setPaying(null)} />}
    </SectionCard>
  )
}

function PayDialog({ expense, onClose }: { expense: Expense; onClose: () => void }) {
  const { t } = useTranslation()
  const [amount, setAmount] = useState(String(expense.balance))
  const [date, setDate] = useState(todayIso())
  const [paidFrom, setPaidFrom] = useState<CashAccount>('BANK')
  const [reference, setReference] = useState('')
  const save = useAccountingMutation(() => accountingApi.payExpense(expense.id, {
    amount: Number(amount), date, paidFrom, reference: reference || undefined,
  }), 'accounting.expenses.paid')
  const tooMuch = Number(amount) > Number(expense.balance) + 0.005
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('accounting.expenses.pay')}
                description={`${expense.description ?? expense.categoryName} · ${t('accounting.expenses.toPay')} ${money(expense.balance)}`}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!(Number(amount) > 0) || tooMuch) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="pyAmount" label={t('accounting.amount')} error={tooMuch ? t('accounting.expenses.overBalance') : undefined}>
          <Input id="pyAmount" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} required />
        </FormField>
        <FormField id="pyDate" label={t('accounting.date')}><Input id="pyDate" type="date" value={date} onChange={(e) => setDate(e.target.value)} /></FormField>
        <FormField id="pyFrom" label={t('accounting.expenses.paidFrom')}>
          <Select id="pyFrom" value={paidFrom} onChange={(e) => setPaidFrom(e.target.value as CashAccount)}>
            {CASH_ACCOUNTS.map((c) => <option key={c} value={c}>{t(`accounting.cashAccounts.${c}`)}</option>)}
          </Select>
        </FormField>
        <FormField id="pyRef" label={t('accounting.reference')}><Input id="pyRef" value={reference} onChange={(e) => setReference(e.target.value)} /></FormField>
      </div>
    </FormDialog>
  )
}
