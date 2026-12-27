import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { TFunction } from 'i18next'
import { Pencil, Plus, Trash2, Wand2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatMoney } from '@/core/utils/format'
import { payrollApi } from '../api/payrollApi'
import { usePayrollMutation, usePayrollQuery } from '../hooks/usePayrollQueries'
import { CALCULATION_TYPES, COMPONENT_TYPES, type CalculationType, type ComponentType, type SalaryComponent, type Structure } from '../types'

const num = (v: unknown) => (v === undefined || v === null || v === '' ? '' : String(Number(v)))

/** Describes the rate valid today in a few words. */
function currentRate(c: SalaryComponent, t: TFunction) {
  const today = new Date().toLocaleDateString('en-CA')
  const rates = c.rates.filter((r) => r.effectiveFrom <= today && (!r.effectiveTo || r.effectiveTo >= today))
  if (c.calculation === 'TAX_TABLE') return t('payroll.brackets', { count: rates.length })
  const r = rates[0]
  if (!r) return c.code === 'BASIC' ? t('payroll.perEmployee') : '—'
  if (c.calculation === 'FIXED') return Number(r.fixedAmount) > 0 ? formatMoney(r.fixedAmount) : t('payroll.perEmployee')
  return `${Number(r.ratePercent)}% ${c.calculation === 'PERCENT_OF_BASIC' ? t('payroll.ofBasic') : t('payroll.ofGross')}`
}

/** Components with effective-dated rates (PAYE table, NSSF, WCF, SDL, HESLB …) and salary structures. */
export function SetupTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.PAYROLL_MANAGE)
  const components = usePayrollQuery(['components'], payrollApi.components)
  const structures = usePayrollQuery(['structures'], payrollApi.structures)
  const defaults = usePayrollMutation(() => payrollApi.defaults(), 'payroll.defaultsLoaded')
  const [component, setComponent] = useState<SalaryComponent | 'add' | null>(null)
  const [structure, setStructure] = useState<Structure | 'add' | null>(null)
  return (
    <div className="grid gap-6">
      <section className="grid gap-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="font-medium">{t('payroll.components')}</h3>
            <p className="text-sm text-muted-foreground">{t('payroll.componentsHint')}</p>
          </div>
          {manage && (
            <div className="flex flex-wrap gap-2">
              <Button variant="outline" onClick={() => defaults.mutate(undefined)}><Wand2 /> {t('payroll.loadDefaults')}</Button>
              <Button onClick={() => setComponent('add')}><Plus /> {t('payroll.addComponent')}</Button>
            </div>
          )}
        </div>
        <SimpleTable rows={components.data} loading={components.isLoading} rowKey={(c) => c.id} empty={t('payroll.noComponents')}
          columns={[
            { key: 'n', header: t('payroll.component'), cell: (c) => (
              <span className="font-medium">{c.name} <span className="text-xs text-muted-foreground">{c.code}</span>
                {c.statutory && <Badge variant="outline" className="ml-1">{t('payroll.statutoryBadge')}</Badge>}
                {!c.active && <Badge variant="secondary" className="ml-1">{t('hr.leave.inactive')}</Badge>}
              </span>
            ) },
            { key: 't', header: t('payroll.kind'), cell: (c) => t(`payroll.type.${c.type}`) },
            { key: 'r', header: t('payroll.rateToday'), cell: (c) => currentRate(c, t) },
            { key: 'x', header: t('payroll.taxTreatment'), cell: (c) => c.type === 'DEDUCTION'
              ? (c.calculation === 'TAX_TABLE' ? '—' : c.taxable ? t('payroll.afterTax') : t('payroll.beforeTax'))
              : c.type === 'EARNING' ? (c.taxable ? t('payroll.taxable') : t('payroll.notTaxable')) : '—' },
            { key: 'a', header: '', className: 'text-right', cell: (c) => manage && <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setComponent(c)}><Pencil /></Button> },
          ]} />
      </section>
      <section className="grid gap-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="font-medium">{t('payroll.structures')}</h3>
          {manage && <Button variant="outline" onClick={() => setStructure('add')}><Plus /> {t('payroll.addStructure')}</Button>}
        </div>
        <SimpleTable rows={structures.data} loading={structures.isLoading} rowKey={(s) => s.id} empty={t('payroll.noStructures')}
          columns={[
            { key: 'n', header: t('students.fields.name'), cell: (s) => <span className="font-medium">{s.name}<span className="block text-xs font-normal text-muted-foreground">{s.description}</span></span> },
            { key: 'c', header: t('payroll.components'), cell: (s) => <span className="flex flex-wrap gap-1 text-xs">{s.components.map((c) => <span key={c.componentId} className="rounded bg-muted px-1.5 py-0.5">{c.code}{c.defaultAmount ? ` ${formatMoney(c.defaultAmount)}` : ''}</span>)}</span> },
            { key: 'e', header: t('payroll.employees'), className: 'text-right', cell: (s) => s.employees },
            { key: 'a', header: '', className: 'text-right', cell: (s) => manage && <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setStructure(s)}><Pencil /></Button> },
          ]} />
      </section>
      {component && <ComponentDialog component={component === 'add' ? undefined : component} onClose={() => setComponent(null)} />}
      {structure && <StructureDialog structure={structure === 'add' ? undefined : structure} components={components.data ?? []} onClose={() => setStructure(null)} />}
    </div>
  )
}

interface RateRow { key: string; from: string; to: string; lower: string; upper: string; fixed: string; percent: string }

function ComponentDialog({ component, onClose }: { component?: SalaryComponent; onClose: () => void }) {
  const { t } = useTranslation()
  const [code, setCode] = useState(component?.code ?? '')
  const [name, setName] = useState(component?.name ?? '')
  const [type, setType] = useState<ComponentType>(component?.type ?? 'EARNING')
  const [calculation, setCalculation] = useState<CalculationType>(component?.calculation ?? 'FIXED')
  const [taxable, setTaxable] = useState(component?.taxable ?? true)
  const [statutory, setStatutory] = useState(component?.statutory ?? false)
  const [active, setActive] = useState(component?.active ?? true)
  const [order, setOrder] = useState(String(component?.sortOrder ?? 100))
  const [rates, setRates] = useState<RateRow[]>(() => (component?.rates ?? []).map((r) => ({
    key: crypto.randomUUID(), from: r.effectiveFrom, to: r.effectiveTo ?? '', lower: num(r.lowerBound), upper: num(r.upperBound),
    fixed: num(r.fixedAmount), percent: num(r.ratePercent),
  })))
  const table = calculation === 'TAX_TABLE'
  const percent = calculation === 'PERCENT_OF_BASIC' || calculation === 'PERCENT_OF_GROSS'
  const n = (v: string) => (v === '' ? undefined : Number(v))
  const save = usePayrollMutation(() => {
    const body = { code: code.trim().toUpperCase(), name: name.trim(), type, calculation, taxable, statutory, active, sortOrder: Number(order),
      rates: rates.map((r) => ({ effectiveFrom: r.from, effectiveTo: r.to || undefined, lowerBound: table ? n(r.lower) : undefined,
        upperBound: table ? n(r.upper) : undefined, fixedAmount: n(r.fixed), ratePercent: n(r.percent) })) }
    return component ? payrollApi.updateComponent(component.id, body) : payrollApi.createComponent(body)
  })
  const setRate = (key: string, patch: Partial<RateRow>) => setRates((all) => all.map((r) => (r.key === key ? { ...r, ...patch } : r)))
  return (
    <FormDialog open wide onOpenChange={(o) => !o && onClose()} title={component ? t('payroll.editComponent') : t('payroll.addComponent')}
                description={t('payroll.ratesHint')} pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!code.trim() || !name.trim() || rates.some((r) => !r.from)) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-3">
        <FormField id="pcCode" label={t('grading.code')}><Input id="pcCode" value={code} disabled={Boolean(component)} onChange={(e) => setCode(e.target.value)} /></FormField>
        <FormField id="pcName" label={t('students.fields.name')} className="sm:col-span-2"><Input id="pcName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
        <FormField id="pcType" label={t('payroll.kind')}>
          <Select id="pcType" value={type} disabled={Boolean(component)} onChange={(e) => setType(e.target.value as ComponentType)}>
            {COMPONENT_TYPES.map((x) => <option key={x} value={x}>{t(`payroll.type.${x}`)}</option>)}
          </Select>
        </FormField>
        <FormField id="pcCalc" label={t('payroll.calculation')}>
          <Select id="pcCalc" value={calculation} onChange={(e) => setCalculation(e.target.value as CalculationType)}>
            {CALCULATION_TYPES.map((x) => <option key={x} value={x}>{t(`payroll.calc.${x}`)}</option>)}
          </Select>
        </FormField>
        <FormField id="pcOrder" label={t('payroll.order')}><Input id="pcOrder" type="number" value={order} onChange={(e) => setOrder(e.target.value)} /></FormField>
      </div>
      <div className="flex flex-wrap gap-4 text-sm">
        <label className="flex items-center gap-2"><input type="checkbox" className="size-4 accent-primary" checked={taxable} onChange={(e) => setTaxable(e.target.checked)} />
          {type === 'DEDUCTION' ? t('payroll.afterTaxCheck') : t('payroll.taxable')}</label>
        <label className="flex items-center gap-2"><input type="checkbox" className="size-4 accent-primary" checked={statutory} onChange={(e) => setStatutory(e.target.checked)} /> {t('payroll.statutoryBadge')}</label>
        <label className="flex items-center gap-2"><input type="checkbox" className="size-4 accent-primary" checked={active} onChange={(e) => setActive(e.target.checked)} /> {t('hr.leave.active')}</label>
      </div>
      <div className="grid gap-2">
        <span className="text-sm font-medium">{t('payroll.rates')}</span>
        <p className="text-xs text-muted-foreground">{table ? t('payroll.tableColumns') : percent ? t('payroll.percentColumns') : t('payroll.fixedColumns')}</p>
        {rates.map((r) => (
          <div key={r.key} className={`grid items-center gap-2 ${table ? 'grid-cols-[8.5rem_8.5rem_6rem_6rem_6rem_4.5rem_auto]' : 'grid-cols-[8.5rem_8.5rem_7rem_auto]'} overflow-x-auto`}>
            <Input aria-label={t('finance.from')} type="date" value={r.from} onChange={(e) => setRate(r.key, { from: e.target.value })} />
            <Input aria-label={t('finance.to')} type="date" value={r.to} onChange={(e) => setRate(r.key, { to: e.target.value })} />
            {table && <Input aria-label={t('payroll.lower')} type="number" value={r.lower} onChange={(e) => setRate(r.key, { lower: e.target.value })} />}
            {table && <Input aria-label={t('payroll.upper')} type="number" value={r.upper} onChange={(e) => setRate(r.key, { upper: e.target.value })} />}
            {(table || !percent) && <Input aria-label={t('payroll.fixed')} type="number" value={r.fixed} onChange={(e) => setRate(r.key, { fixed: e.target.value })} />}
            {(table || percent) && <Input aria-label={t('payroll.percent')} type="number" step="0.01" value={r.percent} onChange={(e) => setRate(r.key, { percent: e.target.value })} />}
            <Button type="button" size="icon" variant="ghost" aria-label={t('common.remove')} onClick={() => setRates((all) => all.filter((x) => x.key !== r.key))}><Trash2 /></Button>
          </div>
        ))}
        <Button type="button" variant="outline" className="justify-self-start"
                onClick={() => setRates((all) => [...all, { key: crypto.randomUUID(), from: new Date().toLocaleDateString('en-CA'), to: '', lower: '', upper: '', fixed: '0', percent: '0' }])}>
          <Plus /> {t('payroll.addRate')}
        </Button>
      </div>
    </FormDialog>
  )
}

function StructureDialog({ structure, components, onClose }: { structure?: Structure; components: SalaryComponent[]; onClose: () => void }) {
  const { t } = useTranslation()
  const [name, setName] = useState(structure?.name ?? '')
  const [description, setDescription] = useState(structure?.description ?? '')
  const [active, setActive] = useState(structure?.active ?? true)
  const [selected, setSelected] = useState<Record<string, string>>(() => Object.fromEntries((structure?.components ?? [])
    .map((c) => [c.componentId, num(c.defaultAmount)])))
  const save = usePayrollMutation(() => {
    const body = { name: name.trim(), description: description.trim() || undefined, active,
      components: Object.entries(selected).map(([componentId, amount]) => ({ componentId, defaultAmount: amount === '' ? undefined : Number(amount) })) }
    return structure ? payrollApi.updateStructure(structure.id, body) : payrollApi.createStructure(body)
  })
  return (
    <FormDialog open wide onOpenChange={(o) => !o && onClose()} title={structure ? t('payroll.editStructure') : t('payroll.addStructure')}
                description={t('payroll.structureHint')} pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!name.trim()) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="psName" label={t('students.fields.name')}><Input id="psName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
        <FormField id="psDesc" label={t('hr.notes')}><Input id="psDesc" value={description} onChange={(e) => setDescription(e.target.value)} /></FormField>
      </div>
      <label className="flex items-center gap-2 text-sm"><input type="checkbox" className="size-4 accent-primary" checked={active} onChange={(e) => setActive(e.target.checked)} /> {t('hr.leave.active')}</label>
      <div className="grid gap-1">
        {components.filter((c) => c.code !== 'BASIC').map((c) => {
          const on = c.id in selected
          return (
            <div key={c.id} className="grid grid-cols-[1fr_8rem] items-center gap-2">
              <label className="flex items-center gap-2 text-sm">
                <input type="checkbox" className="size-4 accent-primary" checked={on}
                       onChange={(e) => setSelected((all) => { const next = { ...all }; if (e.target.checked) next[c.id] = ''; else delete next[c.id]; return next })} />
                {c.name} <span className="text-xs text-muted-foreground">{t(`payroll.type.${c.type}`)}</span>
              </label>
              {on && c.calculation === 'FIXED' && (
                <Input aria-label={t('payroll.defaultAmount')} type="number" min="0" placeholder={t('payroll.defaultAmount')} value={selected[c.id]}
                       onChange={(e) => setSelected((all) => ({ ...all, [c.id]: e.target.value }))} />
              )}
            </div>
          )
        })}
      </div>
    </FormDialog>
  )
}
