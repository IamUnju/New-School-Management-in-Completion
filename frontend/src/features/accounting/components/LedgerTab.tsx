import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Lock, LockOpen, Pencil, Plus, Wand2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate, formatDateTime } from '@/core/utils/format'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { accountingApi } from '../api/accountingApi'
import { useAccountingMutation, useAccounts, useCategories } from '../hooks/useAccountingQueries'
import type { Account, AccountType, Category } from '../types'
import { money, SectionCard } from './AccountingUi'

const TYPES: AccountType[] = ['ASSET', 'LIABILITY', 'EQUITY', 'INCOME', 'EXPENSE']

/** Chart of accounts, income/expense categories and financial periods. */
export function LedgerTab() {
  return (
    <div className="grid gap-4">
      <AccountsSection />
      <div className="grid gap-4 xl:grid-cols-2">
        <CategoriesSection />
        <PeriodsSection />
      </div>
    </div>
  )
}

function AccountsSection() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const accounts = useAccounts()
  const [type, setType] = useState<AccountType | ''>('')
  const [editing, setEditing] = useState<Account | 'new' | null>(null)
  const setup = useAccountingMutation(() => accountingApi.setup(), 'accounting.ledger.setupDone')
  const canPost = can(Permissions.ACCOUNTING_JOURNAL_POST)
  const rows = accounts.data?.filter((a) => !type || a.type === type)
  return (
    <SectionCard title={t('accounting.ledger.accounts')} actions={canPost && (
      <>
        <Button size="sm" variant="outline" disabled={setup.isPending} onClick={() => setup.mutate(undefined)} title={t('accounting.ledger.setupHint')}>
          <Wand2 /> {t('accounting.ledger.setup')}
        </Button>
        <Button size="sm" onClick={() => setEditing('new')}><Plus /> {t('accounting.ledger.newAccount')}</Button>
      </>
    )}>
      <Select aria-label={t('accounting.ledger.type')} className="w-48" value={type} onChange={(e) => setType(e.target.value as AccountType | '')}>
        <option value="">{t('accounting.ledger.allTypes')}</option>
        {TYPES.map((x) => <option key={x} value={x}>{t(`accounting.accountTypes.${x}`)}</option>)}
      </Select>
      <SimpleTable rows={rows} loading={accounts.isLoading} rowKey={(a) => a.id} empty={t('accounting.ledger.noAccounts')} columns={[
        { key: 'code', header: t('accounting.ledger.code'), className: 'w-20', cell: (a) => <span className="font-mono text-xs">{a.code}</span> },
        { key: 'name', header: t('accounting.account'), cell: (a) => (
          <span className={a.active ? '' : 'text-muted-foreground line-through'}>
            {a.name}{a.system && <Badge variant="outline" className="ml-2">{t('accounting.ledger.system')}</Badge>}
            {a.description && <span className="block text-xs text-muted-foreground">{a.description}</span>}
          </span>
        ) },
        { key: 'type', header: t('accounting.ledger.type'), className: 'hidden sm:table-cell', cell: (a) => t(`accounting.accountTypes.${a.type}`) },
        { key: 'bal', header: t('accounting.ledger.balance'), className: 'text-right', cell: (a) => <span className="tabular-nums">{money(a.balance)}</span> },
        { key: 'edit', header: '', className: 'w-12 text-right', cell: (a) => canPost && (
          <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setEditing(a)}><Pencil /></Button>
        ) },
      ]} />
      {editing && <AccountDialog account={editing === 'new' ? undefined : editing} accounts={accounts.data ?? []} onClose={() => setEditing(null)} />}
    </SectionCard>
  )
}

function AccountDialog({ account, accounts, onClose }: { account?: Account; accounts: Account[]; onClose: () => void }) {
  const { t } = useTranslation()
  const [code, setCode] = useState(account?.code ?? '')
  const [name, setName] = useState(account?.name ?? '')
  const [type, setType] = useState<AccountType>(account?.type ?? 'EXPENSE')
  const [parentId, setParentId] = useState(account?.parentId ?? '')
  const [description, setDescription] = useState(account?.description ?? '')
  const [active, setActive] = useState(account?.active ?? true)
  const body = () => ({ code: code.trim(), name: name.trim(), type, parentId: parentId || undefined, description: description || undefined, active })
  const save = useAccountingMutation(() => (account ? accountingApi.updateAccount(account.id, body()) : accountingApi.createAccount(body())))
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={account ? t('accounting.ledger.editAccount') : t('accounting.ledger.newAccount')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!code.trim() || !name.trim()) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="acCode" label={t('accounting.ledger.code')}><Input id="acCode" value={code} maxLength={20} onChange={(e) => setCode(e.target.value)} disabled={account?.system} required /></FormField>
        <FormField id="acType" label={t('accounting.ledger.type')}>
          <Select id="acType" value={type} onChange={(e) => setType(e.target.value as AccountType)} disabled={account?.system}>
            {TYPES.map((x) => <option key={x} value={x}>{t(`accounting.accountTypes.${x}`)}</option>)}
          </Select>
        </FormField>
        <FormField id="acName" label={t('accounting.ledger.name')} className="sm:col-span-2"><Input id="acName" value={name} maxLength={150} onChange={(e) => setName(e.target.value)} required /></FormField>
        <FormField id="acParent" label={t('accounting.ledger.parent')} className="sm:col-span-2">
          <Select id="acParent" value={parentId} onChange={(e) => setParentId(e.target.value)}>
            <option value="">—</option>
            {accounts.filter((a) => a.type === type && a.id !== account?.id).map((a) => <option key={a.id} value={a.id}>{a.code} {a.name}</option>)}
          </Select>
        </FormField>
        <FormField id="acDesc" label={t('accounting.description')} className="sm:col-span-2"><Input id="acDesc" value={description} maxLength={255} onChange={(e) => setDescription(e.target.value)} /></FormField>
      </div>
      <label className="flex items-center gap-2 text-sm"><Checkbox checked={active} onChange={(e) => setActive(e.target.checked)} /> {t('accounting.ledger.active')}</label>
    </FormDialog>
  )
}

function CategoriesSection() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const categories = useCategories()
  const [editing, setEditing] = useState<{ kind: 'income' | 'expense'; category?: Category } | null>(null)
  const canPost = can(Permissions.ACCOUNTING_JOURNAL_POST)
  return (
    <SectionCard title={t('accounting.ledger.categories')} actions={canPost && (
      <>
        <Button size="sm" variant="outline" onClick={() => setEditing({ kind: 'income' })}><Plus /> {t('accounting.ledger.incomeCategory')}</Button>
        <Button size="sm" variant="outline" onClick={() => setEditing({ kind: 'expense' })}><Plus /> {t('accounting.ledger.expenseCategory')}</Button>
      </>
    )}>
      {(['income', 'expense'] as const).map((kind) => (
        <div key={kind} className="grid gap-2">
          <h3 className="text-sm font-semibold">{t(`accounting.ledger.${kind}Categories`)}</h3>
          <SimpleTable rows={categories.data?.[kind]} loading={categories.isLoading} rowKey={(c) => c.id} empty={t('accounting.ledger.noCategories')} columns={[
            { key: 'name', header: t('accounting.category'), cell: (c) => <span className="font-medium">{c.name}</span> },
            { key: 'acc', header: t('accounting.account'), cell: (c) => <span className="text-sm">{c.accountCode} {c.accountName}</span> },
            { key: 'edit', header: '', className: 'w-12 text-right', cell: (c) => canPost && (
              <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setEditing({ kind, category: c })}><Pencil /></Button>
            ) },
          ]} />
        </div>
      ))}
      {editing && <CategoryDialog kind={editing.kind} category={editing.category} onClose={() => setEditing(null)} />}
    </SectionCard>
  )
}

function CategoryDialog({ kind, category, onClose }: { kind: 'income' | 'expense'; category?: Category; onClose: () => void }) {
  const { t } = useTranslation()
  const accounts = useAccounts()
  const [name, setName] = useState(category?.name ?? '')
  const [accountId, setAccountId] = useState(category?.accountId ?? '')
  const save = useAccountingMutation(() => (category
    ? accountingApi.updateCategory(kind, category.id, { name: name.trim(), accountId })
    : accountingApi.createCategory(kind, { name: name.trim(), accountId })))
  const wanted: AccountType = kind === 'income' ? 'INCOME' : 'EXPENSE'
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t(`accounting.ledger.${kind}Category`)} description={t('accounting.ledger.categoryHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!name.trim() || !accountId) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="ctName" label={t('accounting.ledger.name')}><Input id="ctName" value={name} maxLength={100} onChange={(e) => setName(e.target.value)} required /></FormField>
      <FormField id="ctAcc" label={t('accounting.account')}>
        <Select id="ctAcc" value={accountId} onChange={(e) => setAccountId(e.target.value)} required>
          <option value="">{t('common.choose')}</option>
          {accounts.data?.filter((a) => a.active && a.type === wanted).map((a) => <option key={a.id} value={a.id}>{a.code} {a.name}</option>)}
        </Select>
      </FormField>
    </FormDialog>
  )
}

function PeriodsSection() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const school = useSchoolKey()
  const periods = useQuery({ queryKey: ['accounting', school, 'periods'], queryFn: accountingApi.periods, enabled: school !== 'none' })
  const close = useAccountingMutation((id: string) => accountingApi.closePeriod(id), 'accounting.ledger.periodClosed')
  const reopen = useAccountingMutation((id: string) => accountingApi.reopenPeriod(id), 'accounting.ledger.periodReopened')
  const [adding, setAdding] = useState(false)
  const canClose = can(Permissions.ACCOUNTING_PERIOD_CLOSE)
  return (
    <SectionCard title={t('accounting.ledger.periods')} actions={canClose &&
      <Button size="sm" variant="outline" onClick={() => setAdding(true)}><Plus /> {t('accounting.ledger.newPeriod')}</Button>}>
      <p className="text-sm text-muted-foreground">{t('accounting.ledger.periodsHint')}</p>
      <SimpleTable rows={periods.data} loading={periods.isLoading} rowKey={(p) => p.id} empty={t('accounting.ledger.noPeriods')} columns={[
        { key: 'name', header: t('accounting.ledger.period'), cell: (p) => (
          <span><span className="font-medium">{p.name}</span><span className="block text-xs text-muted-foreground">{formatDate(p.startDate)} – {formatDate(p.endDate)}</span></span>
        ) },
        { key: 'j', header: t('accounting.journals.title'), className: 'text-right', cell: (p) => p.journals },
        { key: 'status', header: t('finance.status'), cell: (p) => (
          <span>
            <Badge variant={p.status === 'OPEN' ? 'success' : 'outline'}>{t(`accounting.periodStatus.${p.status}`)}</Badge>
            {p.closedAt && <span className="block text-xs text-muted-foreground">{p.closedByName} · {formatDateTime(p.closedAt)}</span>}
          </span>
        ) },
        { key: 'a', header: '', className: 'text-right', cell: (p) => canClose && (p.status === 'OPEN'
          ? <Button size="sm" variant="outline" disabled={close.isPending} onClick={() => close.mutate(p.id)}><Lock /> {t('accounting.ledger.close')}</Button>
          : <Button size="sm" variant="ghost" disabled={reopen.isPending} onClick={() => reopen.mutate(p.id)}><LockOpen /> {t('accounting.ledger.reopen')}</Button>) },
      ]} />
      {adding && <PeriodDialog onClose={() => setAdding(false)} />}
    </SectionCard>
  )
}

function PeriodDialog({ onClose }: { onClose: () => void }) {
  const { t } = useTranslation()
  const [name, setName] = useState('')
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')
  const save = useAccountingMutation(() => accountingApi.createPeriod({ name: name.trim(), startDate, endDate }))
  const valid = name.trim() && startDate && endDate && endDate >= startDate
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('accounting.ledger.newPeriod')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="pdName" label={t('accounting.ledger.name')}><Input id="pdName" value={name} maxLength={50} onChange={(e) => setName(e.target.value)} required /></FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="pdStart" label={t('accounting.from')}><Input id="pdStart" type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} required /></FormField>
        <FormField id="pdEnd" label={t('accounting.to')}><Input id="pdEnd" type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} required /></FormField>
      </div>
    </FormDialog>
  )
}
