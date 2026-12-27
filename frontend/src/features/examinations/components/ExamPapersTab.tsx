import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { FileStack, Pencil, Plus, Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate } from '@/core/utils/format'
import { toast } from '@/core/hooks/useToast'
import { useSubjects } from '@/features/academics/hooks/useAcademicsQueries'
import { useClasses, useClassrooms } from '@/features/school/hooks/useSchoolQueries'
import { papersApi } from '../api/resultsApi'
import { useExamSubjects, useResultsMutation, useSchedule } from '../hooks/useResultsQueries'
import type { Examination, Sitting } from '../types'

/** Subjects sat (maximum / pass marks), the papers made from them, and the sitting schedule per class. */
export function ExamPapersTab({ exam }: { exam: Examination }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const subjects = useExamSubjects(exam.id)
  const editable = can(Permissions.EXAMINATION_MANAGE) && ['PLANNED', 'REGISTRATION_OPEN', 'IN_PROGRESS'].includes(exam.status)
  const [editing, setEditing] = useState(false)
  const papers = useResultsMutation(() => papersApi.generatePapers(exam.id), 'exams.papers.generated')
  return (
    <div className="grid gap-6">
      <section className="grid gap-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="text-lg font-semibold">{t('exams.papers.subjects')}</h3>
            <p className="text-sm text-muted-foreground">{t('exams.papers.hint')}</p>
          </div>
          {editable && (
            <div className="flex flex-wrap gap-2">
              <Button variant="outline" onClick={() => setEditing(true)}><Pencil /> {t('exams.papers.editSubjects')}</Button>
              <Button disabled={papers.isPending || (subjects.data?.length ?? 0) === 0}
                      onClick={async () => {
                        const r = await papers.mutateAsync(undefined)
                        toast.success(t('exams.papers.result', { created: r.created, existing: r.existing }))
                      }}>
                <FileStack /> {t('exams.papers.generate')}
              </Button>
            </div>
          )}
        </div>
        <SimpleTable rows={subjects.data} loading={subjects.isLoading} rowKey={(s) => s.id} empty={t('exams.papers.noSubjects')}
          columns={[
            { key: 's', header: t('exams.papers.subject'), cell: (s) => <span className="font-medium">{s.subjectName} <span className="text-xs text-muted-foreground">{s.subjectCode}</span></span> },
            { key: 'm', header: t('exams.papers.maximum'), className: 'text-right', cell: (s) => Number(s.maximumMarks) },
            { key: 'p', header: t('exams.papers.pass'), className: 'text-right', cell: (s) => (s.passMarks !== undefined && s.passMarks !== null ? Number(s.passMarks) : '—') },
            { key: 'c', header: t('exams.papers.papers'), className: 'text-right', cell: (s) => s.papers },
          ]} />
      </section>
      <ScheduleSection exam={exam} editable={editable} />
      {editing && <SubjectsDialog exam={exam} onClose={() => setEditing(false)} />}
    </div>
  )
}

interface SubjectRow { key: string; subjectId: string; maximum: string; pass: string }

function SubjectsDialog({ exam, onClose }: { exam: Examination; onClose: () => void }) {
  const { t } = useTranslation()
  const all = useSubjects()
  const current = useExamSubjects(exam.id)
  const [rows, setRows] = useState<SubjectRow[]>(() => (current.data ?? []).map((s) => ({
    key: s.id, subjectId: s.subjectId, maximum: String(Number(s.maximumMarks)), pass: s.passMarks !== undefined && s.passMarks !== null ? String(Number(s.passMarks)) : '',
  })))
  const save = useResultsMutation(() => papersApi.setSubjects(exam.id, rows.filter((r) => r.subjectId).map((r) => ({
    subjectId: r.subjectId, maximumMarks: Number(r.maximum), passMarks: r.pass === '' ? null : Number(r.pass),
  }))))
  const update = (key: string, patch: Partial<SubjectRow>) => setRows((list) => list.map((r) => (r.key === key ? { ...r, ...patch } : r)))
  const used = new Set(rows.map((r) => r.subjectId))
  const addAll = () => setRows((list) => [...list, ...(all.data ?? []).filter((s) => s.active && !used.has(s.id))
    .map((s) => ({ key: crypto.randomUUID(), subjectId: s.id, maximum: '100', pass: '' }))])
  const valid = rows.every((r) => !r.subjectId || (Number(r.maximum) > 0 && (r.pass === '' || Number(r.pass) <= Number(r.maximum))))
  return (
    <FormDialog open wide onOpenChange={(o) => !o && onClose()} title={t('exams.papers.editSubjects')} description={t('exams.papers.subjectsHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-2">
        {rows.map((r) => (
          <div key={r.key} className="grid grid-cols-[1fr_5rem_5rem_auto] items-center gap-2">
            <Select aria-label={t('exams.papers.subject')} value={r.subjectId} onChange={(e) => update(r.key, { subjectId: e.target.value })}>
              <option value="">—</option>
              {all.data?.filter((s) => s.id === r.subjectId || !used.has(s.id)).map((s) => <option key={s.id} value={s.id}>{s.name} ({s.code})</option>)}
            </Select>
            <Input aria-label={t('exams.papers.maximum')} type="number" min="1" value={r.maximum} onChange={(e) => update(r.key, { maximum: e.target.value })} />
            <Input aria-label={t('exams.papers.pass')} type="number" min="0" placeholder={t('exams.papers.pass')} value={r.pass} onChange={(e) => update(r.key, { pass: e.target.value })} />
            <Button type="button" size="icon" variant="ghost" aria-label={t('common.remove')} onClick={() => setRows((list) => list.filter((x) => x.key !== r.key))}><Trash2 /></Button>
          </div>
        ))}
      </div>
      <div className="flex flex-wrap gap-2">
        <Button type="button" variant="outline" onClick={() => setRows((list) => [...list, { key: crypto.randomUUID(), subjectId: '', maximum: '100', pass: '' }])}><Plus /> {t('common.add')}</Button>
        <Button type="button" variant="ghost" onClick={addAll}>{t('exams.papers.addAll')}</Button>
      </div>
    </FormDialog>
  )
}

function ScheduleSection({ exam, editable }: { exam: Examination; editable: boolean }) {
  const { t } = useTranslation()
  const schedule = useSchedule(exam.id)
  const [dialog, setDialog] = useState<Sitting | 'add' | null>(null)
  const remove = useResultsMutation((id: string) => papersApi.removeSitting(exam.id, id), 'common.deleted')
  return (
    <section className="grid gap-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-lg font-semibold">{t('exams.schedule.title')}</h3>
        {editable && <Button variant="outline" onClick={() => setDialog('add')}><Plus /> {t('exams.schedule.add')}</Button>}
      </div>
      <SimpleTable rows={schedule.data} loading={schedule.isLoading} rowKey={(s) => s.id} empty={t('exams.schedule.empty')}
        columns={[
          { key: 'd', header: t('exams.schedule.date'), cell: (s) => <span className="whitespace-nowrap">{formatDate(s.date)}<span className="block text-xs text-muted-foreground">{s.startTime.slice(0, 5)}–{s.endTime.slice(0, 5)}</span></span> },
          { key: 'c', header: t('finance.class'), cell: (s) => s.className },
          { key: 's', header: t('exams.papers.subject'), cell: (s) => <span className="font-medium">{s.subjectName}</span> },
          { key: 'r', header: t('exams.schedule.room'), cell: (s) => s.classroomName ?? '—' },
          { key: 'a', header: '', className: 'text-right', cell: (s) => editable && (
            <span className="flex justify-end gap-1">
              <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setDialog(s)}><Pencil /></Button>
              <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => remove.mutate(s.id)}><Trash2 /></Button>
            </span>
          ) },
        ]} />
      {dialog && <SittingDialog exam={exam} sitting={dialog === 'add' ? undefined : dialog} onClose={() => setDialog(null)} />}
    </section>
  )
}

function SittingDialog({ exam, sitting, onClose }: { exam: Examination; sitting?: Sitting; onClose: () => void }) {
  const { t } = useTranslation()
  const subjects = useExamSubjects(exam.id)
  const classes = useClasses(exam.academicYearId)
  const rooms = useClassrooms()
  const [subjectId, setSubjectId] = useState(sitting?.examinationSubjectId ?? '')
  const [classId, setClassId] = useState(sitting?.classId ?? '')
  const [date, setDate] = useState(sitting?.date ?? exam.startDate ?? '')
  const [start, setStart] = useState(sitting?.startTime.slice(0, 5) ?? '08:00')
  const [end, setEnd] = useState(sitting?.endTime.slice(0, 5) ?? '10:00')
  const [room, setRoom] = useState(sitting?.classroomId ?? '')
  const save = useResultsMutation(() => {
    const body = { examinationSubjectId: subjectId, classId, date, startTime: start, endTime: end, classroomId: room || undefined }
    return sitting ? papersApi.updateSitting(exam.id, sitting.id, body) : papersApi.addSitting(exam.id, body)
  })
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={sitting ? t('exams.schedule.edit') : t('exams.schedule.add')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!subjectId || !classId || !date) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="stSubject" label={t('exams.papers.subject')}>
          <Select id="stSubject" value={subjectId} disabled={Boolean(sitting)} onChange={(e) => setSubjectId(e.target.value)}>
            <option value="">—</option>
            {subjects.data?.map((s) => <option key={s.id} value={s.id}>{s.subjectName}</option>)}
          </Select>
        </FormField>
        <FormField id="stClass" label={t('finance.class')}>
          <Select id="stClass" value={classId} disabled={Boolean(sitting)} onChange={(e) => setClassId(e.target.value)}>
            <option value="">—</option>
            {classes.data?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </Select>
        </FormField>
        <FormField id="stDate" label={t('exams.schedule.date')}><Input id="stDate" type="date" value={date} min={exam.startDate} max={exam.endDate} onChange={(e) => setDate(e.target.value)} /></FormField>
        <FormField id="stRoom" label={t('exams.schedule.room')}>
          <Select id="stRoom" value={room} onChange={(e) => setRoom(e.target.value)}>
            <option value="">—</option>
            {rooms.data?.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
          </Select>
        </FormField>
        <FormField id="stStart" label={t('exams.schedule.start')}><Input id="stStart" type="time" value={start} onChange={(e) => setStart(e.target.value)} /></FormField>
        <FormField id="stEnd" label={t('exams.schedule.end')}><Input id="stEnd" type="time" value={end} onChange={(e) => setEnd(e.target.value)} /></FormField>
      </div>
    </FormDialog>
  )
}
