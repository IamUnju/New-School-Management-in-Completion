import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Download, Pencil, Plus, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { toast } from '@/core/hooks/useToast'
import { gradingApi } from '../api/resultsApi'
import { useAssessmentTypes, useGradingSystems, useResultsMutation } from '../hooks/useResultsQueries'
import type { AssessmentTypeInfo, GradingSystem } from '../types'

const num = (value: unknown) => (value === undefined || value === null || value === '' ? '' : String(Number(value)))

/** Grading per education level (bands, points, divisions) and assessment weights: all editable school data. */
export function GradingTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const systems = useGradingSystems()
  const types = useAssessmentTypes()
  const manage = can(Permissions.EXAMINATION_MANAGE)
  const [editing, setEditing] = useState<GradingSystem | null>(null)
  const [typeDialog, setTypeDialog] = useState<AssessmentTypeInfo | 'add' | null>(null)
  const defaults = useResultsMutation(() => gradingApi.defaults(), 'grading.defaultsLoaded')
  return (
    <div className="grid gap-6">
      <section className="grid gap-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="text-lg font-semibold">{t('grading.systems')}</h3>
            <p className="text-sm text-muted-foreground">{t('grading.systemsHint')}</p>
          </div>
          {manage && (
            <Button variant="outline" disabled={defaults.isPending} onClick={async () => {
              const r = await defaults.mutateAsync(undefined)
              toast.success(t('grading.defaultsResult', { systems: r.gradingSystemsCreated, types: r.assessmentTypesCreated }))
            }}><Download /> {t('grading.loadDefaults')}</Button>
          )}
        </div>
        {systems.data?.length === 0 && <p className="rounded-xl border bg-card p-6 text-center text-sm text-muted-foreground">{t('grading.none')}</p>}
        <div className="grid gap-3 lg:grid-cols-2">
          {systems.data?.map((s) => (
            <article key={s.id} className="grid gap-2 rounded-xl border bg-card p-4">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <h4 className="font-semibold">{s.name}</h4>
                  <p className="text-xs text-muted-foreground">{s.levelName}</p>
                </div>
                {manage && <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setEditing(s)}><Pencil /></Button>}
              </div>
              <div className="flex flex-wrap gap-1 text-xs">
                <Badge variant="secondary">{t(`grading.type.${s.gradingType}`)}</Badge>
                {s.bestNSubjects && <Badge variant="outline">{t('grading.bestN', { n: s.bestNSubjects })}</Badge>}
                <Badge variant="outline">{s.usesPositions ? t('grading.positions') : t('grading.noPositions')}</Badge>
              </div>
              <div className="flex flex-wrap gap-1 text-xs">
                {s.grades.map((g) => (
                  <span key={g.grade} className="rounded-md bg-muted px-2 py-1">
                    <b>{g.grade}</b>{g.minimumPercentage !== undefined && g.minimumPercentage !== null ? ` ${num(g.minimumPercentage)}–${num(g.maximumPercentage)}` : ''}
                    {g.points !== undefined && g.points !== null ? ` · ${num(g.points)}` : ''}
                  </span>
                ))}
              </div>
              {s.divisions.length > 0 && (
                <div className="flex flex-wrap gap-1 text-xs">
                  {s.divisions.map((d) => <span key={d.division} className="rounded-md border px-2 py-1">{t('results.division')} {d.division}: {num(d.minimumPoints)}–{num(d.maximumPoints)}</span>)}
                </div>
              )}
            </article>
          ))}
        </div>
      </section>
      <section className="grid gap-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="text-lg font-semibold">{t('grading.types')}</h3>
            <p className="text-sm text-muted-foreground">{t('grading.typesHint')}</p>
          </div>
          {manage && <Button variant="outline" onClick={() => setTypeDialog('add')}><Plus /> {t('grading.addType')}</Button>}
        </div>
        <SimpleTable rows={types.data} loading={types.isLoading} rowKey={(x) => x.id} empty={t('grading.noTypes')}
          columns={[
            { key: 'n', header: t('finance.name'), cell: (x) => <span className="font-medium">{x.name} <span className="text-xs text-muted-foreground">{x.code}</span>{x.mainExamination && <Badge className="ml-1" variant="outline">{t('grading.main')}</Badge>}</span> },
            { key: 'w', header: t('grading.weights'), cell: (x) => (
              <span className="flex flex-wrap gap-1 text-xs">
                {x.levelWeights.map((w) => <span key={w.levelId} className="rounded-md bg-muted px-2 py-0.5">{w.levelName}: {num(w.effectiveWeight) || '—'}</span>)}
              </span>
            ) },
            { key: 'a', header: '', className: 'text-right', cell: (x) => manage && <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setTypeDialog(x)}><Pencil /></Button> },
          ]} />
      </section>
      {editing && <SystemDialog system={editing} onClose={() => setEditing(null)} />}
      {typeDialog && <TypeDialog type={typeDialog === 'add' ? undefined : typeDialog} onClose={() => setTypeDialog(null)} />}
    </div>
  )
}

interface BandRow { key: string; min: string; max: string; grade: string; points: string; remarks: string }
interface DivisionRow { key: string; division: string; min: string; max: string }

function SystemDialog({ system, onClose }: { system: GradingSystem; onClose: () => void }) {
  const { t } = useTranslation()
  const competency = system.gradingType === 'COMPETENCY'
  const [name, setName] = useState(system.name)
  const [bestN, setBestN] = useState(system.bestNSubjects ? String(system.bestNSubjects) : '')
  const [positions, setPositions] = useState(system.usesPositions)
  const [bands, setBands] = useState<BandRow[]>(() => system.grades.map((g) => ({
    key: crypto.randomUUID(), min: num(g.minimumPercentage), max: num(g.maximumPercentage), grade: g.grade, points: num(g.points), remarks: g.remarks ?? '',
  })))
  const [divisions, setDivisions] = useState<DivisionRow[]>(() => system.divisions.map((d) => ({
    key: crypto.randomUUID(), division: d.division, min: num(d.minimumPoints), max: num(d.maximumPoints),
  })))
  const toNumber = (value: string) => (value.trim() === '' ? null : Number(value))
  const save = useResultsMutation(() => gradingApi.updateSystem(system.id, {
    name: name.trim(), bestNSubjects: competency ? null : toNumber(bestN), usesPositions: competency ? false : positions,
    grades: bands.map((b) => ({ minimumPercentage: competency ? null : toNumber(b.min), maximumPercentage: competency ? null : toNumber(b.max),
      grade: b.grade.trim(), points: toNumber(b.points), remarks: b.remarks.trim() || null })),
    divisions: competency ? [] : divisions.map((d) => ({ division: d.division.trim(), minimumPoints: Number(d.min), maximumPoints: Number(d.max) })),
  }))
  const setBand = (key: string, patch: Partial<BandRow>) => setBands((all) => all.map((b) => (b.key === key ? { ...b, ...patch } : b)))
  const setDivision = (key: string, patch: Partial<DivisionRow>) => setDivisions((all) => all.map((d) => (d.key === key ? { ...d, ...patch } : d)))
  return (
    <FormDialog open wide onOpenChange={(o) => !o && onClose()} title={t('grading.editSystem', { level: system.levelName })}
                description={t('grading.editHint')} pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!name.trim() || bands.some((b) => !b.grade.trim())) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="gsName" label={t('finance.name')}><Input id="gsName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
      {!competency && (
        <div className="grid gap-3 sm:grid-cols-2">
          <FormField id="gsBest" label={t('grading.bestNLabel')} hint={t('grading.bestNHint')}>
            <Input id="gsBest" type="number" min="1" max="20" value={bestN} onChange={(e) => setBestN(e.target.value)} />
          </FormField>
          <label className="flex items-center gap-2 self-end pb-2 text-sm">
            <input type="checkbox" className="size-4 accent-primary" checked={positions} onChange={(e) => setPositions(e.target.checked)} /> {t('grading.positions')}
          </label>
        </div>
      )}
      <div className="grid gap-2">
        <span className="text-sm font-medium">{t('grading.bands')}</span>
        {bands.map((b) => (
          <div key={b.key} className={`grid items-center gap-2 ${competency ? 'grid-cols-[1fr_4rem_1fr_auto]' : 'grid-cols-[4rem_4rem_4rem_4rem_1fr_auto]'}`}>
            {!competency && <Input aria-label={t('grading.min')} type="number" step="0.01" value={b.min} onChange={(e) => setBand(b.key, { min: e.target.value })} />}
            {!competency && <Input aria-label={t('grading.max')} type="number" step="0.01" value={b.max} onChange={(e) => setBand(b.key, { max: e.target.value })} />}
            <Input aria-label={t('results.grade')} value={b.grade} onChange={(e) => setBand(b.key, { grade: e.target.value })} />
            <Input aria-label={t('results.points')} type="number" step="0.1" value={b.points} onChange={(e) => setBand(b.key, { points: e.target.value })} />
            <Input aria-label={t('results.remarks')} value={b.remarks} onChange={(e) => setBand(b.key, { remarks: e.target.value })} />
            <Button type="button" size="icon" variant="ghost" aria-label={t('common.remove')} onClick={() => setBands((all) => all.filter((x) => x.key !== b.key))}><Trash2 /></Button>
          </div>
        ))}
        <p className="text-xs text-muted-foreground">{competency ? t('grading.competencyColumns') : t('grading.bandColumns')}</p>
        <Button type="button" variant="outline" className="justify-self-start" onClick={() => setBands((all) => [...all, { key: crypto.randomUUID(), min: '', max: '', grade: '', points: '', remarks: '' }])}>
          <Plus /> {t('grading.addBand')}
        </Button>
      </div>
      {!competency && (
        <div className="grid gap-2">
          <span className="text-sm font-medium">{t('grading.divisions')}</span>
          {divisions.map((d) => (
            <div key={d.key} className="grid grid-cols-[4rem_5rem_5rem_auto] items-center gap-2">
              <Input aria-label={t('results.division')} value={d.division} onChange={(e) => setDivision(d.key, { division: e.target.value })} />
              <Input aria-label={t('grading.minPoints')} type="number" value={d.min} onChange={(e) => setDivision(d.key, { min: e.target.value })} />
              <Input aria-label={t('grading.maxPoints')} type="number" value={d.max} onChange={(e) => setDivision(d.key, { max: e.target.value })} />
              <Button type="button" size="icon" variant="ghost" aria-label={t('common.remove')} onClick={() => setDivisions((all) => all.filter((x) => x.key !== d.key))}><Trash2 /></Button>
            </div>
          ))}
          <Button type="button" variant="outline" className="justify-self-start" onClick={() => setDivisions((all) => [...all, { key: crypto.randomUUID(), division: '', min: '', max: '' }])}>
            <Plus /> {t('grading.addDivision')}
          </Button>
        </div>
      )}
    </FormDialog>
  )
}

function TypeDialog({ type, onClose }: { type?: AssessmentTypeInfo; onClose: () => void }) {
  const { t } = useTranslation()
  const systems = useGradingSystems()
  const levels = type?.levelWeights.map((w) => ({ id: w.levelId, name: w.levelName }))
    ?? (systems.data ?? []).map((s) => ({ id: s.levelId, name: s.levelName ?? '' }))
  const [code, setCode] = useState(type?.code ?? '')
  const [name, setName] = useState(type?.name ?? '')
  const [weight, setWeight] = useState(num(type?.defaultWeight))
  const [main, setMain] = useState(type?.mainExamination ?? false)
  const [weights, setWeights] = useState<Record<string, string>>(() => Object.fromEntries((type?.levelWeights ?? []).map((w) => [w.levelId, num(w.weight)])))
  const body = () => ({
    code: code.trim(), name: name.trim(), defaultWeight: weight === '' ? null : Number(weight), mainExamination: main,
    levelWeights: levels.map((l) => ({ levelId: l.id, weight: (weights[l.id] ?? '') === '' ? null : Number(weights[l.id]) })),
  })
  const save = useResultsMutation(() => (type ? gradingApi.updateType(type.id, body()) : gradingApi.createType(body())))
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={type ? t('grading.editType') : t('grading.addType')} description={t('grading.weightsHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!code.trim() || !name.trim()) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="atCode" label={t('grading.code')}><Input id="atCode" value={code} disabled={Boolean(type)} onChange={(e) => setCode(e.target.value.toUpperCase())} /></FormField>
        <FormField id="atName" label={t('finance.name')}><Input id="atName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
        <FormField id="atWeight" label={t('grading.defaultWeight')}><Input id="atWeight" type="number" min="0" max="100" value={weight} onChange={(e) => setWeight(e.target.value)} /></FormField>
        <label className="flex items-center gap-2 self-end pb-2 text-sm">
          <input type="checkbox" className="size-4 accent-primary" checked={main} onChange={(e) => setMain(e.target.checked)} /> {t('grading.main')}
        </label>
      </div>
      <div className="grid gap-2 sm:grid-cols-2">
        {levels.map((l) => (
          <FormField key={l.id} id={`atw-${l.id}`} label={l.name}>
            <Input id={`atw-${l.id}`} type="number" min="0" max="100" placeholder={weight || '—'} value={weights[l.id] ?? ''}
                   onChange={(e) => setWeights((all) => ({ ...all, [l.id]: e.target.value }))} />
          </FormField>
        ))}
      </div>
    </FormDialog>
  )
}
