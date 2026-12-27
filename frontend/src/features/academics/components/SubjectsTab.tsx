import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Pencil, Plus, Wand2 } from 'lucide-react'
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
import { academicsApi } from '../api/academicsApi'
import { useAcademicsMutation, useSubjects } from '../hooks/useAcademicsQueries'
import { SUBJECT_CATEGORIES, type Subject, type SubjectCategory } from '../types'

export function SubjectsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.ACADEMICS_MANAGE)
  const subjects = useSubjects()
  const [dialog, setDialog] = useState<Subject | 'add' | null>(null)
  const defaults = useAcademicsMutation(() => academicsApi.setupDefaults(), 'academics.defaultsLoaded')
  return (
    <div className="grid gap-4">
      {manage && (
        <div className="flex flex-wrap gap-2">
          <Button onClick={() => setDialog('add')}><Plus /> {t('academics.subjects.add')}</Button>
          <Button variant="outline" disabled={defaults.isPending} onClick={() => defaults.mutate(undefined)}>
            <Wand2 /> {t('academics.loadDefaults')}
          </Button>
        </div>
      )}
      <SimpleTable
        rows={subjects.data} loading={subjects.isLoading} rowKey={(s) => s.id} empty={t('academics.subjects.empty')}
        columns={[
          { key: 'code', header: t('academics.subjects.code'), cell: (s) => <code className="text-xs">{s.code}</code> },
          { key: 'name', header: t('students.fields.name'), cell: (s) => <span className="font-medium">{s.name}</span> },
          { key: 'cat', header: t('academics.subjects.category'), cell: (s) => (s.category ? t(`academics.category.${s.category}`) : '—') },
          {
            key: 'status', header: t('students.fields.status'),
            cell: (s) => <Badge variant={s.active ? 'success' : 'secondary'}>{s.active ? t('academics.active') : t('academics.inactive')}</Badge>,
          },
          {
            key: 'a', header: '', className: 'w-14 text-right',
            cell: (s) => manage && <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setDialog(s)}><Pencil /></Button>,
          },
        ]}
      />
      {dialog && <SubjectDialog subject={dialog === 'add' ? undefined : dialog} onClose={() => setDialog(null)} />}
    </div>
  )
}

function SubjectDialog({ subject, onClose }: { subject?: Subject; onClose: () => void }) {
  const { t } = useTranslation()
  const [code, setCode] = useState(subject?.code ?? '')
  const [name, setName] = useState(subject?.name ?? '')
  const [category, setCategory] = useState<SubjectCategory | ''>(subject?.category ?? '')
  const [active, setActive] = useState(subject?.active ?? true)
  const save = useAcademicsMutation(() => {
    const body = { code: code.trim(), name: name.trim(), category: category || undefined, active }
    return subject ? academicsApi.updateSubject(subject.id, body) : academicsApi.createSubject(body)
  })
  const valid = code.trim() && name.trim()
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={subject ? t('academics.subjects.edit') : t('academics.subjects.add')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-[8rem_1fr]">
        <FormField id="sbCode" label={t('academics.subjects.code')}><Input id="sbCode" value={code} onChange={(e) => setCode(e.target.value)} /></FormField>
        <FormField id="sbName" label={t('students.fields.name')}><Input id="sbName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
      </div>
      <FormField id="sbCat" label={t('academics.subjects.category')} hint={t('academics.subjects.categoryHint')}>
        <Select id="sbCat" value={category} onChange={(e) => setCategory(e.target.value as SubjectCategory | '')}>
          <option value="">—</option>
          {SUBJECT_CATEGORIES.map((c) => <option key={c} value={c}>{t(`academics.category.${c}`)}</option>)}
        </Select>
      </FormField>
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" className="size-4 accent-primary" checked={active} onChange={(e) => setActive(e.target.checked)} /> {t('academics.active')}
      </label>
    </FormDialog>
  )
}
