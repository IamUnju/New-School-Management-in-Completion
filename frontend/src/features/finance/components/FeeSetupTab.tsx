import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Archive, CheckCircle2, Copy, Pencil, Plus, Trash2, Wand2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { ConfirmDialog } from '@/components/dialogs/ConfirmDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate } from '@/core/utils/format'
import { useAcademicYears, useEducationLevels } from '@/features/school/hooks/useSchoolQueries'
import { useDefaultYearId } from '@/features/students/hooks/useDefaultYearId'
import { financeApi } from '../api/financeApi'
import { useFeeCategories, useFeeStructures, useFinanceMutation, useScholarships } from '../hooks/useFinanceQueries'
import { APPLIES_TO, type AppliesTo, type FeeCategory, type FeeStructure, type Scholarship, type ScholarshipType } from '../types'
import { Money } from './FinanceUi'

export function FeeSetupTab() {
  const { t } = useTranslation()
  return (
    <div className="grid gap-8">
      <StructuresSection />
      <section className="grid gap-3">
        <h3 className="text-lg font-semibold">{t('finance.categories.title')}</h3>
        <CategoriesSection />
      </section>
      <section className="grid gap-3">
        <h3 className="text-lg font-semibold">{t('finance.scholarships.title')}</h3>
        <ScholarshipsSection />
      </section>
    </div>
  )
}

function StructuresSection() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.FINANCE_FEE_MANAGE)
  const years = useAcademicYears()
  const defaultYear = useDefaultYearId()
  const [chosenYear, setYearId] = useState<string>()
  const yearId = chosenYear ?? defaultYear
  const structures = useFeeStructures(yearId)
  const [dialog, setDialog] = useState<FeeStructure | 'add' | null>(null)
  const [copying, setCopying] = useState(false)
  const [deleting, setDeleting] = useState<FeeStructure | null>(null)
  const act = useFinanceMutation(({ id, action }: { id: string; action: 'activate' | 'archive' | 'duplicate' }) =>
    action === 'activate' ? financeApi.activateStructure(id) : action === 'archive' ? financeApi.archiveStructure(id) : financeApi.duplicateStructure(id))
  const remove = useFinanceMutation((id: string) => financeApi.deleteStructure(id), 'common.deleted')
  const year = years.data?.find((y) => y.id === yearId)
  return (
    <section className="grid gap-3">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h3 className="text-lg font-semibold">{t('finance.structures.title')}</h3>
          <p className="text-sm text-muted-foreground">{t('finance.structures.hint')}</p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Select aria-label={t('finance.year')} value={yearId ?? ''} onChange={(e) => setYearId(e.target.value)} className="w-36">
            {years.data?.map((y) => <option key={y.id} value={y.id}>{y.name}</option>)}
          </Select>
          {manage && <Button variant="outline" onClick={() => setCopying(true)}><Copy /> {t('finance.structures.copy')}</Button>}
          {manage && <Button onClick={() => setDialog('add')}><Plus /> {t('finance.structures.add')}</Button>}
        </div>
      </div>
      {structures.isLoading && <p className="text-sm text-muted-foreground">{t('common.pleaseWait')}</p>}
      {structures.data?.length === 0 && <p className="rounded-xl border bg-card p-6 text-center text-sm text-muted-foreground">{t('finance.structures.empty')}</p>}
      <div className="grid gap-3 lg:grid-cols-2">
        {structures.data?.map((s) => (
          <div key={s.id} className="min-w-0 rounded-xl border bg-card p-4">
            <div className="flex flex-wrap items-start justify-between gap-2">
              <div>
                <div className="font-semibold">{s.name}</div>
                <div className="text-sm text-muted-foreground">{s.gradeLevelName} · {t('finance.structures.from', { date: formatDate(s.effectiveFrom) })}</div>
              </div>
              <Badge variant={s.status === 'ACTIVE' ? 'success' : s.status === 'DRAFT' ? 'secondary' : 'outline'}>{t(`finance.structureStatus.${s.status}`)}</Badge>
            </div>
            <table className="mt-3 w-full text-sm">
              <tbody>
                {s.items.map((i) => (
                  <tr key={i.id} className="border-b last:border-0">
                    <td className="py-1.5">{i.categoryName}{i.appliesTo !== 'ALL' && <span className="ml-1 text-xs text-muted-foreground">({t(`finance.appliesTo.${i.appliesTo}`)})</span>}</td>
                    <td className="py-1.5 text-muted-foreground">{i.termName ?? t('finance.structures.annual')}</td>
                    <td className="py-1.5 text-right"><Money value={i.amount} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
            <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
              <span className="text-sm">{t('finance.structures.total')}: <Money className="font-semibold" value={s.total} /></span>
              {manage && (
                <div className="flex flex-wrap gap-1">
                  {s.status === 'DRAFT' && <Button size="sm" variant="ghost" onClick={() => setDialog(s)}><Pencil /> {t('common.edit')}</Button>}
                  {s.status === 'DRAFT' && <Button size="sm" onClick={() => act.mutate({ id: s.id, action: 'activate' })}><CheckCircle2 /> {t('finance.structures.activate')}</Button>}
                  {s.status === 'ACTIVE' && <Button size="sm" variant="ghost" onClick={() => act.mutate({ id: s.id, action: 'archive' })}><Archive /> {t('finance.structures.archive')}</Button>}
                  <Button size="sm" variant="ghost" onClick={() => act.mutate({ id: s.id, action: 'duplicate' })}><Copy /> {t('finance.structures.duplicate')}</Button>
                  {s.status === 'DRAFT' && <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => setDeleting(s)}><Trash2 /></Button>}
                </div>
              )}
            </div>
          </div>
        ))}
      </div>
      {dialog && year && <StructureDialog structure={dialog === 'add' ? undefined : dialog} yearId={year.id} onClose={() => setDialog(null)} />}
      {copying && yearId && <CopyDialog toYearId={yearId} onClose={() => setCopying(false)} />}
      <ConfirmDialog open={Boolean(deleting)} title={t('finance.structures.deleteTitle')} description={deleting?.name} destructive
                     pending={remove.isPending} onOpenChange={(open) => !open && setDeleting(null)}
                     onConfirm={async () => { if (deleting) { await remove.mutateAsync(deleting.id); setDeleting(null) } }} />
    </section>
  )
}

interface ItemRow { key: number; categoryId: string; termId: string; amount: string; dueDate: string }

function StructureDialog({ structure, yearId, onClose }: { structure?: FeeStructure; yearId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const years = useAcademicYears()
  const levels = useEducationLevels()
  const categories = useFeeCategories()
  const year = years.data?.find((y) => y.id === yearId)
  const grades = (levels.data ?? []).flatMap((l) => l.gradeLevels ?? [])
  const [name, setName] = useState(structure?.name ?? '')
  const [gradeLevelId, setGradeLevelId] = useState(structure?.gradeLevelId ?? '')
  const [effectiveFrom, setEffectiveFrom] = useState(structure?.effectiveFrom ?? year?.startDate ?? '')
  const [rows, setRows] = useState<ItemRow[]>(() => (structure?.items ?? []).map((i, n) => ({
    key: n, categoryId: i.categoryId, termId: i.termId ?? '', amount: String(i.amount), dueDate: i.dueDate ?? '',
  })))
  const [next, setNext] = useState(1000)
  const save = useFinanceMutation(() => {
    const body = {
      academicYearId: yearId, gradeLevelId, name: name.trim(), effectiveFrom,
      items: rows.filter((r) => r.categoryId && r.amount !== '').map((r) => ({
        categoryId: r.categoryId, termId: r.termId || undefined, amount: Number(r.amount), dueDate: r.dueDate || undefined,
      })),
    }
    return structure ? financeApi.updateStructure(structure.id, body) : financeApi.createStructure(body)
  })
  const update = (key: number, patch: Partial<ItemRow>) => setRows((all) => all.map((r) => (r.key === key ? { ...r, ...patch } : r)))
  const valid = name.trim() && gradeLevelId && effectiveFrom && rows.some((r) => r.categoryId && Number(r.amount) >= 0 && r.amount !== '')
  return (
    <FormDialog open wide onOpenChange={(open) => !open && onClose()} title={structure ? t('finance.structures.edit') : t('finance.structures.add')}
                description={t('finance.structures.dialogHint')} pending={save.isPending}
                error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-3">
        <FormField id="fsGrade" label={t('finance.gradeLevel')}>
          <Select id="fsGrade" value={gradeLevelId} disabled={Boolean(structure)} onChange={(e) => {
            setGradeLevelId(e.target.value)
            const g = grades.find((x) => x.id === e.target.value)
            if (g && !name) setName(`${g.name} ${year?.name ?? ''}`.trim())
          }}>
            <option value="">{t('common.choose')}</option>
            {grades.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
          </Select>
        </FormField>
        <FormField id="fsName" label={t('finance.structures.name')} className="sm:col-span-2"><Input id="fsName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
      </div>
      <FormField id="fsFrom" label={t('finance.structures.effectiveFrom')}><Input id="fsFrom" type="date" value={effectiveFrom} onChange={(e) => setEffectiveFrom(e.target.value)} /></FormField>
      <div className="grid gap-2">
        <div className="text-sm font-medium">{t('finance.structures.items')}</div>
        {rows.map((r) => (
          <div key={r.key} className="grid grid-cols-2 gap-2 sm:grid-cols-[1.4fr_1fr_1fr_1fr_auto]">
            <Select aria-label={t('finance.category')} value={r.categoryId} onChange={(e) => update(r.key, { categoryId: e.target.value })}>
              <option value="">{t('finance.category')}</option>
              {categories.data?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </Select>
            <Select aria-label={t('finance.term')} value={r.termId} onChange={(e) => update(r.key, { termId: e.target.value })}>
              <option value="">{t('finance.structures.annual')}</option>
              {year?.terms.map((term) => <option key={term.id} value={term.id}>{term.name}</option>)}
            </Select>
            <Input aria-label={t('finance.amount')} type="number" min="0" inputMode="decimal" placeholder={t('finance.amount')} value={r.amount} onChange={(e) => update(r.key, { amount: e.target.value })} />
            <Input aria-label={t('finance.dueDate')} type="date" value={r.dueDate} onChange={(e) => update(r.key, { dueDate: e.target.value })} />
            <Button type="button" size="icon" variant="ghost" aria-label={t('common.remove')} onClick={() => setRows((all) => all.filter((x) => x.key !== r.key))}><Trash2 /></Button>
          </div>
        ))}
        <Button type="button" variant="outline" className="justify-self-start" onClick={() => { setRows((all) => [...all, { key: next, categoryId: '', termId: year?.terms[0]?.id ?? '', amount: '', dueDate: '' }]); setNext(next + 1) }}>
          <Plus /> {t('finance.structures.addItem')}
        </Button>
      </div>
    </FormDialog>
  )
}

function CopyDialog({ toYearId, onClose }: { toYearId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const years = useAcademicYears()
  const others = years.data?.filter((y) => y.id !== toYearId) ?? []
  const [from, setFrom] = useState('')
  const to = years.data?.find((y) => y.id === toYearId)
  const copy = useFinanceMutation(() => financeApi.copyStructures(from, toYearId), 'finance.structures.copied')
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('finance.structures.copy')}
                description={t('finance.structures.copyHint', { year: to?.name })} pending={copy.isPending}
                error={copy.isError ? problemMessage(copy.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!from) return; await copy.mutateAsync(undefined); onClose() }}>
      <FormField id="cpFrom" label={t('finance.structures.copyFrom')}>
        <Select id="cpFrom" value={from} onChange={(e) => setFrom(e.target.value)}>
          <option value="">{t('common.choose')}</option>
          {others.map((y) => <option key={y.id} value={y.id}>{y.name}</option>)}
        </Select>
      </FormField>
      {others.length === 0 && <p className="text-sm text-muted-foreground">{t('finance.structures.noOtherYear')}</p>}
    </FormDialog>
  )
}

function CategoriesSection() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.FINANCE_FEE_MANAGE)
  const categories = useFeeCategories()
  const [dialog, setDialog] = useState<FeeCategory | 'add' | null>(null)
  const defaults = useFinanceMutation(() => financeApi.loadDefaults(), 'finance.categories.defaultsLoaded')
  return (
    <div className="grid gap-3">
      {manage && (
        <div className="flex flex-wrap gap-2">
          <Button variant="outline" onClick={() => setDialog('add')}><Plus /> {t('finance.categories.add')}</Button>
          <Button variant="ghost" disabled={defaults.isPending} onClick={() => defaults.mutate(undefined)}><Wand2 /> {t('finance.categories.loadDefaults')}</Button>
        </div>
      )}
      <SimpleTable rows={categories.data} loading={categories.isLoading} rowKey={(c) => c.id} empty={t('finance.categories.empty')}
        columns={[
          { key: 'code', header: t('finance.code'), cell: (c) => <code className="text-xs">{c.code}</code> },
          { key: 'name', header: t('finance.name'), cell: (c) => <span className="font-medium">{c.name}</span> },
          { key: 'applies', header: t('finance.categories.appliesTo'), cell: (c) => t(`finance.appliesTo.${c.appliesTo}`) },
          { key: 'a', header: '', className: 'w-14 text-right', cell: (c) => manage && <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setDialog(c)}><Pencil /></Button> },
        ]} />
      {dialog && <CategoryDialog category={dialog === 'add' ? undefined : dialog} onClose={() => setDialog(null)} />}
    </div>
  )
}

function CategoryDialog({ category, onClose }: { category?: FeeCategory; onClose: () => void }) {
  const { t } = useTranslation()
  const [name, setName] = useState(category?.name ?? '')
  const [code, setCode] = useState(category?.code ?? '')
  const [appliesTo, setAppliesTo] = useState<AppliesTo>(category?.appliesTo ?? 'ALL')
  const save = useFinanceMutation(() => {
    const body = { name: name.trim(), code: code.trim().toUpperCase(), appliesTo }
    return category ? financeApi.updateCategory(category.id, body) : financeApi.createCategory(body)
  })
  const valid = name.trim() && /^[A-Za-z0-9_]{2,30}$/.test(code.trim())
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={category ? t('finance.categories.edit') : t('finance.categories.add')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-[10rem_1fr]">
        <FormField id="fcCode" label={t('finance.code')} hint={t('validation.codeInvalid')}><Input id="fcCode" value={code} onChange={(e) => setCode(e.target.value)} /></FormField>
        <FormField id="fcName" label={t('finance.name')}><Input id="fcName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
      </div>
      <FormField id="fcApplies" label={t('finance.categories.appliesTo')} hint={t('finance.categories.appliesHint')}>
        <Select id="fcApplies" value={appliesTo} onChange={(e) => setAppliesTo(e.target.value as AppliesTo)}>
          {APPLIES_TO.map((a) => <option key={a} value={a}>{t(`finance.appliesTo.${a}`)}</option>)}
        </Select>
      </FormField>
    </FormDialog>
  )
}

function ScholarshipsSection() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.FINANCE_DISCOUNT_MANAGE)
  const scholarships = useScholarships()
  const [dialog, setDialog] = useState<Scholarship | 'add' | null>(null)
  return (
    <div className="grid gap-3">
      {manage && <Button variant="outline" className="justify-self-start" onClick={() => setDialog('add')}><Plus /> {t('finance.scholarships.add')}</Button>}
      <SimpleTable rows={scholarships.data} loading={scholarships.isLoading} rowKey={(s) => s.id} empty={t('finance.scholarships.empty')}
        columns={[
          { key: 'name', header: t('finance.name'), cell: (s) => <span className="font-medium">{s.name}</span> },
          { key: 'type', header: t('finance.scholarships.type'), cell: (s) => `${t(`finance.scholarshipType.${s.type}`)}${s.type === 'PERCENTAGE' ? ` ${Number(s.value)}%` : ''}` },
          { key: 'value', header: t('finance.amount'), cell: (s) => (s.type === 'FIXED' ? <Money value={s.value} /> : '—') },
          { key: 'sponsor', header: t('finance.scholarships.sponsor'), cell: (s) => s.sponsorName ?? '—' },
          { key: 'students', header: t('finance.scholarships.students'), cell: (s) => s.students },
          { key: 'a', header: '', className: 'w-14 text-right', cell: (s) => manage && <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setDialog(s)}><Pencil /></Button> },
        ]} />
      {dialog && <ScholarshipDialog scholarship={dialog === 'add' ? undefined : dialog} onClose={() => setDialog(null)} />}
    </div>
  )
}

function ScholarshipDialog({ scholarship, onClose }: { scholarship?: Scholarship; onClose: () => void }) {
  const { t } = useTranslation()
  const [name, setName] = useState(scholarship?.name ?? '')
  const [type, setType] = useState<ScholarshipType>(scholarship?.type ?? 'PERCENTAGE')
  const [value, setValue] = useState(scholarship?.value ? String(scholarship.value) : '')
  const [sponsor, setSponsor] = useState(scholarship?.sponsorName ?? '')
  const save = useFinanceMutation(() => financeApi.saveScholarship(scholarship?.id, {
    name: name.trim(), type, value: type === 'FULL' ? undefined : Number(value), sponsorName: sponsor.trim() || undefined,
  }))
  const valid = name.trim() && (type === 'FULL' || Number(value) > 0)
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={scholarship ? t('finance.scholarships.edit') : t('finance.scholarships.add')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="scName" label={t('finance.name')}><Input id="scName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="scType" label={t('finance.scholarships.type')}>
          <Select id="scType" value={type} onChange={(e) => setType(e.target.value as ScholarshipType)}>
            {(['FULL', 'PERCENTAGE', 'FIXED'] as const).map((x) => <option key={x} value={x}>{t(`finance.scholarshipType.${x}`)}</option>)}
          </Select>
        </FormField>
        {type !== 'FULL' && (
          <FormField id="scValue" label={type === 'PERCENTAGE' ? t('finance.percent') : t('finance.amount')}>
            <Input id="scValue" type="number" min="0" inputMode="decimal" value={value} onChange={(e) => setValue(e.target.value)} />
          </FormField>
        )}
      </div>
      <FormField id="scSponsor" label={t('finance.scholarships.sponsor')}><Input id="scSponsor" value={sponsor} onChange={(e) => setSponsor(e.target.value)} /></FormField>
    </FormDialog>
  )
}
