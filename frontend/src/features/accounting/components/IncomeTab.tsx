import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Plus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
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
import type { CashAccount } from '../types'
import { money, SectionCard } from './AccountingUi'

export const CASH_ACCOUNTS: CashAccount[] = ['BANK', 'MOBILE', 'CASH']

/** Income other than fees (donations, sales …), posted to the ledger as it is recorded. */
export function IncomeTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const school = useSchoolKey()
  const [page, setPage] = useState(0)
  const [adding, setAdding] = useState(false)
  const income = useQuery({
    queryKey: ['accounting', school, 'income', page], queryFn: () => accountingApi.income({ page, size: 20 }),
    enabled: school !== 'none', placeholderData: keepPreviousData,
  })
  return (
    <SectionCard title={t('accounting.income.title')} actions={can(Permissions.ACCOUNTING_JOURNAL_POST) &&
      <Button size="sm" onClick={() => setAdding(true)}><Plus /> {t('accounting.income.record')}</Button>}>
      <SimpleTable rows={income.data?.content} loading={income.isLoading} rowKey={(i) => i.id} empty={t('accounting.income.empty')} columns={[
        { key: 'date', header: t('accounting.date'), cell: (i) => formatDate(i.date) },
        { key: 'cat', header: t('accounting.category'), cell: (i) => <span className="font-medium">{i.categoryName}</span> },
        { key: 'desc', header: t('accounting.description'), cell: (i) => i.description },
        { key: 'into', header: t('accounting.income.receivedInto'), cell: (i) => t(`accounting.cashAccounts.${i.receivedInto}`) },
        { key: 'jv', header: t('accounting.journals.reference'), cell: (i) => <span className="font-mono text-xs">{i.journalReference}</span> },
        { key: 'amount', header: t('accounting.amount'), className: 'text-right', cell: (i) => <span className="font-semibold tabular-nums">{money(i.amount)}</span> },
      ]} />
      {income.data && <Pager page={page} totalPages={income.data.totalPages} total={income.data.totalElements} onChange={setPage} />}
      {adding && <IncomeDialog onClose={() => setAdding(false)} />}
    </SectionCard>
  )
}

function IncomeDialog({ onClose }: { onClose: () => void }) {
  const { t } = useTranslation()
  const categories = useCategories()
  const [categoryId, setCategoryId] = useState('')
  const [amount, setAmount] = useState('')
  const [date, setDate] = useState(todayIso())
  const [receivedInto, setReceivedInto] = useState<CashAccount>('BANK')
  const [reference, setReference] = useState('')
  const [description, setDescription] = useState('')
  const save = useAccountingMutation(() => accountingApi.recordIncome({
    categoryId, amount: Number(amount), date, receivedInto, reference: reference || undefined, description: description || undefined,
  }), 'accounting.income.recorded')
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('accounting.income.record')} description={t('accounting.income.hint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="icCat" label={t('accounting.category')}>
          <Select id="icCat" value={categoryId} onChange={(e) => setCategoryId(e.target.value)} required>
            <option value="">{t('common.choose')}</option>
            {categories.data?.income.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </Select>
        </FormField>
        <FormField id="icAmount" label={t('accounting.amount')}><Input id="icAmount" inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} required /></FormField>
        <FormField id="icDate" label={t('accounting.date')}><Input id="icDate" type="date" value={date} onChange={(e) => setDate(e.target.value)} /></FormField>
        <FormField id="icInto" label={t('accounting.income.receivedInto')}>
          <Select id="icInto" value={receivedInto} onChange={(e) => setReceivedInto(e.target.value as CashAccount)}>
            {CASH_ACCOUNTS.map((c) => <option key={c} value={c}>{t(`accounting.cashAccounts.${c}`)}</option>)}
          </Select>
        </FormField>
        <FormField id="icRef" label={t('accounting.reference')}><Input id="icRef" value={reference} onChange={(e) => setReference(e.target.value)} /></FormField>
        <FormField id="icDesc" label={t('accounting.description')}><Input id="icDesc" value={description} onChange={(e) => setDescription(e.target.value)} /></FormField>
      </div>
    </FormDialog>
  )
}
