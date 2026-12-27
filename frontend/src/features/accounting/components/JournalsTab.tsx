import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Plus, Trash2, Undo2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate, todayIso } from '@/core/utils/format'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { Pager } from '@/features/finance/components/FinanceUi'
import { accountingApi } from '../api/accountingApi'
import { useAccountingMutation, useAccounts } from '../hooks/useAccountingQueries'
import type { JournalSummary } from '../types'
import { JournalStatusBadge, money, SectionCard } from './AccountingUi'

const SOURCES = ['FEE_PAYMENT', 'FEE_REVERSAL', 'PAYROLL', 'EXPENSE_PAYMENT', 'INCOME', 'MANUAL', 'REVERSAL']

export function JournalTable({ rows, loading, compact, onOpen }: { rows?: JournalSummary[]; loading?: boolean; compact?: boolean; onOpen?: (id: string) => void }) {
  const { t } = useTranslation()
  const [opened, setOpened] = useState<string>()
  const open = onOpen ?? setOpened
  return (
    <>
      <SimpleTable rows={rows} loading={loading} rowKey={(j) => j.id} empty={t('accounting.journals.empty')} columns={[
        { key: 'ref', header: t('accounting.journals.reference'), cell: (j) => <button type="button" className="font-medium text-primary-strong hover:underline" onClick={() => open(j.id)}>{j.referenceNumber}</button> },
        { key: 'date', header: t('accounting.date'), cell: (j) => formatDate(j.date) },
        { key: 'desc', header: t('accounting.description'), cell: (j) => <span className="line-clamp-2 max-w-md">{j.description}</span> },
        ...(compact ? [] : [{ key: 'src', header: t('accounting.journals.source'), cell: (j: JournalSummary) => t(`accounting.sources.${j.sourceModule ?? 'MANUAL'}`) }]),
        { key: 'amount', header: t('accounting.amount'), className: 'text-right', cell: (j) => <span className="tabular-nums">{money(j.amount)}</span> },
        { key: 'status', header: t('finance.status'), cell: (j) => <JournalStatusBadge status={j.status} /> },
      ]} />
      {!onOpen && opened && <JournalDialog id={opened} onClose={() => setOpened(undefined)} onOpen={setOpened} />}
    </>
  )
}

/** All journals with filters; manual journals and their reversal. */
export function JournalsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const school = useSchoolKey()
  const [source, setSource] = useState('')
  const [q, setQ] = useState('')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [page, setPage] = useState(0)
  const [adding, setAdding] = useState(false)
  const journals = useQuery({
    queryKey: ['accounting', school, 'journals', source, q, from, to, page],
    queryFn: () => accountingApi.journals({ source: source || undefined, q: q || undefined, from: from || undefined, to: to || undefined, page, size: 20 }),
    enabled: school !== 'none', placeholderData: keepPreviousData,
  })
  return (
    <SectionCard title={t('accounting.journals.title')} actions={can(Permissions.ACCOUNTING_JOURNAL_POST) &&
      <Button size="sm" onClick={() => setAdding(true)}><Plus /> {t('accounting.journals.new')}</Button>}>
      <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-4">
        <Input aria-label={t('accounting.journals.search')} placeholder={t('accounting.journals.search')} value={q} onChange={(e) => { setQ(e.target.value); setPage(0) }} />
        <Select aria-label={t('accounting.journals.source')} value={source} onChange={(e) => { setSource(e.target.value); setPage(0) }}>
          <option value="">{t('accounting.journals.allSources')}</option>
          {SOURCES.map((s) => <option key={s} value={s}>{t(`accounting.sources.${s}`)}</option>)}
        </Select>
        <Input aria-label={t('accounting.from')} type="date" value={from} onChange={(e) => { setFrom(e.target.value); setPage(0) }} />
        <Input aria-label={t('accounting.to')} type="date" value={to} onChange={(e) => { setTo(e.target.value); setPage(0) }} />
      </div>
      <JournalTable rows={journals.data?.content} loading={journals.isLoading} />
      {journals.data && <Pager page={page} totalPages={journals.data.totalPages} total={journals.data.totalElements} onChange={setPage} />}
      {adding && <ManualJournalDialog onClose={() => setAdding(false)} />}
    </SectionCard>
  )
}

function JournalDialog({ id, onClose, onOpen }: { id: string; onClose: () => void; onOpen: (id: string) => void }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const school = useSchoolKey()
  const journal = useQuery({ queryKey: ['accounting', school, 'journal', id], queryFn: () => accountingApi.journal(id) })
  const [reason, setReason] = useState('')
  const reverse = useAccountingMutation(() => accountingApi.reverseJournal(id, reason), 'accounting.journals.reversed')
  const j = journal.data
  return (
    <Dialog open onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="max-h-[90svh] max-w-2xl overflow-y-auto">
        <DialogHeader>
          <DialogTitle>{j?.referenceNumber ?? '…'}</DialogTitle>
          {j && <DialogDescription>{formatDate(j.date)} · {j.periodName} · {t(`accounting.sources.${j.sourceModule ?? 'MANUAL'}`)}</DialogDescription>}
        </DialogHeader>
        {j && (
          <div className="grid gap-3">
            <div className="flex flex-wrap items-center gap-2 text-sm">
              <JournalStatusBadge status={j.status} />
              <span>{j.description}</span>
            </div>
            <SimpleTable rows={j.lines} rowKey={(l) => `${l.accountId}-${l.debit}-${l.credit}-${l.description}`} empty="" columns={[
              { key: 'acc', header: t('accounting.account'), cell: (l) => <span><span className="font-mono text-xs text-muted-foreground">{l.accountCode}</span> {l.accountName}</span> },
              { key: 'dr', header: t('accounting.debit'), className: 'text-right', cell: (l) => Number(l.debit) ? money(l.debit) : '' },
              { key: 'cr', header: t('accounting.credit'), className: 'text-right', cell: (l) => Number(l.credit) ? money(l.credit) : '' },
            ]} />
            <p className="text-right text-sm font-semibold tabular-nums">{money(j.totalDebit)} = {money(j.totalCredit)}</p>
            {j.reversalOf && <Button variant="link" className="justify-start px-0" onClick={() => onOpen(j.reversalOf!)}>{t('accounting.journals.reverses')}</Button>}
            {j.reversedBy && <Button variant="link" className="justify-start px-0" onClick={() => onOpen(j.reversedBy!)}>{t('accounting.journals.reversedByLink')}</Button>}
            {j.status === 'POSTED' && j.sourceModule === 'MANUAL' && can(Permissions.ACCOUNTING_JOURNAL_POST) && (
              <div className="grid gap-2 rounded-xl border p-3">
                <FormField id="jrReason" label={t('accounting.journals.reverseReason')}>
                  <Input id="jrReason" value={reason} onChange={(e) => setReason(e.target.value)} />
                </FormField>
                <Button variant="outline" disabled={reason.trim().length < 3 || reverse.isPending}
                        onClick={async () => { const r = await reverse.mutateAsync(undefined); onOpen(r.id) }}><Undo2 /> {t('accounting.journals.reverse')}</Button>
              </div>
            )}
          </div>
        )}
      </DialogContent>
    </Dialog>
  )
}

interface LineDraft { accountId: string; debit: string; credit: string; description: string }

function ManualJournalDialog({ onClose }: { onClose: () => void }) {
  const { t } = useTranslation()
  const accounts = useAccounts()
  const [date, setDate] = useState(todayIso())
  const [description, setDescription] = useState('')
  const [lines, setLines] = useState<LineDraft[]>([
    { accountId: '', debit: '', credit: '', description: '' }, { accountId: '', debit: '', credit: '', description: '' },
  ])
  const debit = lines.reduce((s, l) => s + (Number(l.debit) || 0), 0)
  const credit = lines.reduce((s, l) => s + (Number(l.credit) || 0), 0)
  const balanced = debit > 0 && Math.abs(debit - credit) < 0.005
  const save = useAccountingMutation(() => accountingApi.postJournal({
    date, description,
    lines: lines.filter((l) => l.accountId && (Number(l.debit) || Number(l.credit))).map((l) => ({
      accountId: l.accountId, debit: Number(l.debit) || 0, credit: Number(l.credit) || 0, description: l.description || undefined,
    })),
  }), 'accounting.journals.posted')
  const set = (i: number, patch: Partial<LineDraft>) => setLines((all) => all.map((l, j) => (j === i ? { ...l, ...patch } : l)))
  return (
    <FormDialog open wide onOpenChange={(o) => !o && onClose()} title={t('accounting.journals.new')} description={t('accounting.journals.newHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                submitLabel={t('accounting.journals.post')}
                onSubmit={async (e) => { e.preventDefault(); if (!balanced) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-3">
        <FormField id="mjDate" label={t('accounting.date')}><Input id="mjDate" type="date" value={date} onChange={(e) => setDate(e.target.value)} /></FormField>
        <FormField id="mjDesc" label={t('accounting.description')} className="sm:col-span-2">
          <Input id="mjDesc" value={description} onChange={(e) => setDescription(e.target.value)} required />
        </FormField>
      </div>
      <div className="grid gap-2">
        {lines.map((l, i) => (
          <div key={i} className="grid grid-cols-[1fr_auto] gap-2 rounded-lg border p-2 sm:grid-cols-[2fr_1fr_1fr_auto]">
            <Select aria-label={t('accounting.account')} value={l.accountId} onChange={(e) => set(i, { accountId: e.target.value })} className="col-span-2 sm:col-span-1">
              <option value="">{t('accounting.account')}…</option>
              {accounts.data?.filter((a) => a.active).map((a) => <option key={a.id} value={a.id}>{a.code} {a.name}</option>)}
            </Select>
            <Input aria-label={t('accounting.debit')} placeholder={t('accounting.debit')} inputMode="decimal" value={l.debit} onChange={(e) => set(i, { debit: e.target.value, credit: e.target.value ? '' : l.credit })} />
            <Input aria-label={t('accounting.credit')} placeholder={t('accounting.credit')} inputMode="decimal" value={l.credit} onChange={(e) => set(i, { credit: e.target.value, debit: e.target.value ? '' : l.debit })} />
            <Button type="button" variant="ghost" size="icon" aria-label={t('common.remove')} disabled={lines.length <= 2}
                    onClick={() => setLines((all) => all.filter((_, j) => j !== i))}><Trash2 /></Button>
          </div>
        ))}
        <Button type="button" variant="outline" size="sm" className="justify-self-start"
                onClick={() => setLines((all) => [...all, { accountId: '', debit: '', credit: '', description: '' }])}><Plus /> {t('accounting.journals.addLine')}</Button>
      </div>
      <p className={`text-right text-sm font-semibold tabular-nums ${balanced ? 'text-success' : 'text-destructive'}`}>
        {t('accounting.debit')} {money(debit)} · {t('accounting.credit')} {money(credit)} {balanced ? '✓' : `· ${t('accounting.journals.notBalanced')}`}
      </p>
    </FormDialog>
  )
}

