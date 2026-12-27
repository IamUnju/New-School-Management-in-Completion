import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Pencil, Plus, Trash2 } from 'lucide-react'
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
import { useEducationLevels } from '@/features/school/hooks/useSchoolQueries'
import { academicsApi } from '../api/academicsApi'
import { useAcademicsMutation, useCombinations, useSubjects } from '../hooks/useAcademicsQueries'
import type { Combination, CombinationSubjectType } from '../types'

const TYPES: CombinationSubjectType[] = ['PRINCIPAL', 'SUBSIDIARY', 'COMPULSORY']

export function CombinationsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.ACADEMICS_MANAGE)
  const combinations = useCombinations()
  const [dialog, setDialog] = useState<Combination | 'add' | null>(null)
  const remove = useAcademicsMutation((id: string) => academicsApi.deleteCombination(id), 'common.deleted')
  return (
    <div className="grid gap-4">
      {manage && <Button className="justify-self-start" onClick={() => setDialog('add')}><Plus /> {t('academics.combinations.add')}</Button>}
      <SimpleTable
        rows={combinations.data} loading={combinations.isLoading} rowKey={(c) => c.id} empty={t('academics.combinations.empty')}
        columns={[
          { key: 'code', header: t('academics.subjects.code'), cell: (c) => <span className="font-semibold">{c.code}</span> },
          { key: 'name', header: t('students.fields.name'), cell: (c) => c.name ?? '—' },
          {
            key: 'subjects', header: t('academics.combinations.subjects'),
            cell: (c) => (
              <div className="flex flex-wrap gap-1">
                {c.subjects.map((s) => (
                  <Badge key={s.subjectId} variant={s.type === 'PRINCIPAL' ? 'default' : 'secondary'}>
                    {s.subjectCode}{s.type !== 'PRINCIPAL' ? ` · ${t(`academics.combinationType.${s.type}`)}` : ''}
                  </Badge>
                ))}
              </div>
            ),
          },
          {
            key: 'a', header: '', className: 'w-24 text-right',
            cell: (c) => manage && (
              <div className="flex justify-end gap-1">
                <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setDialog(c)}><Pencil /></Button>
                <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => remove.mutate(c.id)}><Trash2 /></Button>
              </div>
            ),
          },
        ]}
      />
      {dialog && <CombinationDialog combination={dialog === 'add' ? undefined : dialog} onClose={() => setDialog(null)} />}
    </div>
  )
}

function CombinationDialog({ combination, onClose }: { combination?: Combination; onClose: () => void }) {
  const { t } = useTranslation()
  const subjects = useSubjects()
  const levels = useEducationLevels()
  const aLevel = levels.data?.find((l) => l.code === 'A_LEVEL')?.id ?? levels.data?.[levels.data.length - 1]?.id ?? ''
  const [code, setCode] = useState(combination?.code ?? '')
  const [name, setName] = useState(combination?.name ?? '')
  const [chosen, setChosen] = useState<Record<string, CombinationSubjectType>>(() =>
    Object.fromEntries((combination?.subjects ?? []).map((s) => [s.subjectId, s.type])))
  const save = useAcademicsMutation(() => {
    const body = {
      code: code.trim(), name: name.trim() || undefined, levelId: combination?.levelId ?? aLevel,
      subjects: Object.entries(chosen).map(([subjectId, type]) => ({ subjectId, type })),
    }
    return combination ? academicsApi.updateCombination(combination.id, body) : academicsApi.createCombination(body)
  })
  return (
    <FormDialog open wide onOpenChange={(open) => !open && onClose()}
                title={combination ? t('academics.combinations.edit') : t('academics.combinations.add')}
                description={t('academics.combinations.hint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!code.trim()) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-[8rem_1fr]">
        <FormField id="cbCode" label={t('academics.subjects.code')}><Input id="cbCode" value={code} onChange={(e) => setCode(e.target.value)} /></FormField>
        <FormField id="cbName" label={t('students.fields.name')}><Input id="cbName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
      </div>
      <div className="grid max-h-72 gap-1 overflow-y-auto rounded-md border p-2">
        {subjects.data?.filter((s) => s.active).map((s) => (
          <div key={s.id} className="flex items-center justify-between gap-2 text-sm">
            <span>{s.name}</span>
            <Select aria-label={s.name} className="h-8 w-40 text-xs" value={chosen[s.id] ?? ''}
                    onChange={(e) => setChosen((current) => {
                      const next = { ...current }
                      if (e.target.value) next[s.id] = e.target.value as CombinationSubjectType
                      else delete next[s.id]
                      return next
                    })}>
              <option value="">—</option>
              {TYPES.map((type) => <option key={type} value={type}>{t(`academics.combinationType.${type}`)}</option>)}
            </Select>
          </div>
        ))}
      </div>
    </FormDialog>
  )
}
