import { useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { CheckCheck, ClipboardList, Download, Eye, Lock, Paperclip, Pencil, Plus, Save, Send, Trash2, Unlock } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { Textarea } from '@/components/ui/textarea'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { PageHeader } from '@/components/forms/PageHeader'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { toast } from '@/core/hooks/useToast'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate } from '@/core/utils/format'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { useAcademicYears } from '@/features/school/hooks/useSchoolQueries'
import { useDefaultYearId } from '@/features/students/hooks/useDefaultYearId'
import { assessmentsApi, saveBlob } from '../api/resultsApi'
import { useAssessments, useAssessmentTypes, useMarkSheet, useResultsMutation, useTeaching } from '../hooks/useResultsQueries'
import type { Assessment, MarkEntry, MarkSheet, TeachingSubject } from '../types'

/** Teacher mark entry: own class subjects → assessments → mark sheet (draft, then submit). */
export default function MarksPage() {
  const { t } = useTranslation()
  useDocumentTitle(t('nav.marks'))
  const years = useAcademicYears()
  const yearId = useDefaultYearId()
  const year = years.data?.find((y) => y.id === yearId)
  const [termId, setTermId] = useState<string>()
  const term = termId ?? year?.terms.find((x) => x.status === 'ACTIVE')?.id ?? year?.terms[0]?.id
  const teaching = useTeaching(term)
  const [subjectId, setSubjectId] = useState<string>()
  const subject = teaching.data?.find((s) => s.classSubjectId === subjectId) ?? teaching.data?.[0]
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.marks')} description={t('marks.intro')} />
      <SchoolRequired>
        <div className="flex flex-wrap gap-2">
          <Select aria-label={t('finance.term')} className="w-40" value={term ?? ''} onChange={(e) => { setTermId(e.target.value); setSubjectId(undefined) }}>
            {year?.terms.map((x) => <option key={x.id} value={x.id}>{x.name}</option>)}
          </Select>
          <Select aria-label={t('marks.subject')} className="min-w-56 flex-1 sm:flex-none" value={subject?.classSubjectId ?? ''} onChange={(e) => setSubjectId(e.target.value)}>
            {teaching.data?.map((s) => (
              <option key={s.classSubjectId} value={s.classSubjectId}>{s.className} · {s.subjectName}{s.mine ? ' ★' : ''}</option>
            ))}
          </Select>
        </div>
        {teaching.data?.length === 0 && <p className="rounded-xl border bg-card p-6 text-center text-sm text-muted-foreground">{t('marks.noSubjects')}</p>}
        {subject && term && <SubjectAssessments key={subject.classSubjectId} subject={subject} termId={term} />}
      </SchoolRequired>
    </div>
  )
}

function SubjectAssessments({ subject, termId }: { subject: TeachingSubject; termId: string }) {
  const { t } = useTranslation()
  const list = useAssessments(termId, subject.classSubjectId)
  const [selected, setSelected] = useState<string>()
  const [dialog, setDialog] = useState<Assessment | 'add' | null>(null)
  const publish = useResultsMutation((id: string) => assessmentsApi.publish(id), 'marks.published')
  const close = useResultsMutation((id: string) => assessmentsApi.close(id), 'marks.closed')
  const remove = useResultsMutation((id: string) => assessmentsApi.remove(id), 'common.deleted')
  const attach = useResultsMutation(({ id, file }: { id: string; file: File }) => assessmentsApi.attach(id, file), 'marks.attached')
  const fileInput = useRef<HTMLInputElement>(null)
  const [attachTo, setAttachTo] = useState<string>()
  const download = async (a: Assessment) => {
    try {
      saveBlob(await assessmentsApi.attachment(a.id), a.attachmentName ?? 'attachment')
    } catch (error) {
      toast.error(problemMessage(error, t('common.failed')))
    }
  }
  return (
    <div className="grid gap-4">
      <section className="grid gap-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="text-lg font-semibold">{subject.className} · {subject.subjectName}
            {subject.teacherName && <span className="block text-sm font-normal text-muted-foreground">{t('marks.teacher', { name: subject.teacherName })}</span>}
          </h3>
          <Button onClick={() => setDialog('add')}><Plus /> {t('marks.addAssessment')}</Button>
        </div>
        <SimpleTable rows={list.data} loading={list.isLoading} rowKey={(a) => a.id} empty={t('marks.noAssessments')}
          columns={[
            { key: 't', header: t('marks.assessment'), cell: (a) => (
              <button type="button" className="text-left font-medium text-primary hover:underline" onClick={() => setSelected(a.id)}>
                {a.title}
                <span className="block text-xs font-normal text-muted-foreground">{a.typeName}{a.assessmentDate ? ` · ${formatDate(a.assessmentDate)}` : ''}{a.dueDate ? ` · ${t('marks.due', { date: formatDate(a.dueDate) })}` : ''}</span>
              </button>
            ) },
            { key: 'm', header: t('marks.maximum'), className: 'text-right', cell: (a) => Number(a.maximumMarks) },
            { key: 'e', header: t('marks.entered'), className: 'text-right', cell: (a) => <span>{a.marksEntered}{a.acceptsSubmissions && <span className="block text-xs text-muted-foreground">{t('marks.submissions', { count: a.submissions })}</span>}</span> },
            { key: 's', header: t('results.statusLabel'), cell: (a) => (
              <span className="flex flex-wrap gap-1">
                {a.examinationId && <Badge variant="outline">{t('marks.paper')}</Badge>}
                <Badge variant={a.status === 'DRAFT' ? 'secondary' : 'outline'}>{t(`marks.status.${a.status}`)}</Badge>
                {a.marksSubmitted && <Badge variant="success"><CheckCheck className="size-3" /> {t('marks.submitted')}</Badge>}
              </span>
            ) },
            { key: 'x', header: '', className: 'text-right', cell: (a) => (
              <span className="flex flex-wrap justify-end gap-1">
                <Button size="sm" variant="outline" onClick={() => setSelected(a.id)}><ClipboardList /> {t('marks.enter')}</Button>
                {a.status === 'DRAFT' && !a.examinationId && <Button size="sm" variant="ghost" onClick={() => publish.mutate(a.id)}><Eye /> {t('marks.publish')}</Button>}
                {a.status === 'PUBLISHED' && a.acceptsSubmissions && <Button size="sm" variant="ghost" onClick={() => close.mutate(a.id)}><Lock /> {t('marks.close')}</Button>}
                {!a.examinationId && <Button size="icon" variant="ghost" aria-label={t('marks.attach')} onClick={() => { setAttachTo(a.id); fileInput.current?.click() }}><Paperclip /></Button>}
                {a.attachmentName && <Button size="icon" variant="ghost" aria-label={t('marks.download')} title={a.attachmentName} onClick={() => download(a)}><Download /></Button>}
                <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setDialog(a)}><Pencil /></Button>
                {a.marksEntered === 0 && <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => remove.mutate(a.id)}><Trash2 /></Button>}
              </span>
            ) },
          ]} />
        <input ref={fileInput} type="file" className="hidden" accept=".pdf,.jpg,.jpeg,.png,.doc,.docx,.xlsx,.pptx,.txt"
               onChange={(e) => { const file = e.target.files?.[0]; if (file && attachTo) attach.mutate({ id: attachTo, file }); e.target.value = '' }} />
      </section>
      {selected && <MarkSheetSection key={selected} id={selected} onClose={() => setSelected(undefined)} />}
      {dialog && <AssessmentDialog subject={subject} termId={termId} assessment={dialog === 'add' ? undefined : dialog} onClose={() => setDialog(null)} />}
    </div>
  )
}

function AssessmentDialog({ subject, termId, assessment, onClose }: { subject: TeachingSubject; termId: string; assessment?: Assessment; onClose: () => void }) {
  const { t } = useTranslation()
  const types = useAssessmentTypes()
  const paper = Boolean(assessment?.examinationId)
  const choices = (types.data ?? []).filter((x) => !x.mainExamination || x.id === assessment?.assessmentTypeId)
  const [typeId, setTypeId] = useState(assessment?.assessmentTypeId ?? '')
  const [title, setTitle] = useState(assessment?.title ?? '')
  const [max, setMax] = useState(assessment ? String(Number(assessment.maximumMarks)) : '100')
  const [date, setDate] = useState(assessment?.assessmentDate ?? '')
  const [due, setDue] = useState(assessment?.dueDate ?? '')
  const [instructions, setInstructions] = useState(assessment?.instructions ?? '')
  const [online, setOnline] = useState(assessment?.acceptsSubmissions ?? false)
  const type = typeId || choices[0]?.id || ''
  const save = useResultsMutation(() => {
    const body = { classSubjectId: subject.classSubjectId, termId, assessmentTypeId: type, title: title.trim(), maximumMarks: Number(max),
      assessmentDate: date || undefined, dueDate: due || undefined, instructions: instructions.trim() || undefined, acceptsSubmissions: online }
    return assessment ? assessmentsApi.update(assessment.id, body) : assessmentsApi.create(body)
  })
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={assessment ? t('marks.editAssessment') : t('marks.addAssessment')}
                description={t('marks.assessmentHint')} pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!title.trim() || !type || !(Number(max) > 0)) return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="asType" label={t('marks.type')}>
          <Select id="asType" value={type} disabled={paper} onChange={(e) => setTypeId(e.target.value)}>
            {choices.map((x) => <option key={x.id} value={x.id}>{x.name}</option>)}
          </Select>
        </FormField>
        <FormField id="asMax" label={t('marks.maximum')}><Input id="asMax" type="number" min="1" value={max} onChange={(e) => setMax(e.target.value)} /></FormField>
      </div>
      <FormField id="asTitle" label={t('marks.title')}><Input id="asTitle" value={title} placeholder={t('marks.titleExample')} onChange={(e) => setTitle(e.target.value)} /></FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="asDate" label={t('marks.date')}><Input id="asDate" type="date" value={date} onChange={(e) => setDate(e.target.value)} /></FormField>
        {!paper && <FormField id="asDue" label={t('marks.dueDate')}><Input id="asDue" type="date" value={due} onChange={(e) => setDue(e.target.value)} /></FormField>}
      </div>
      {!paper && (
        <>
          <FormField id="asInstr" label={t('marks.instructions')}><Textarea id="asInstr" rows={3} value={instructions} onChange={(e) => setInstructions(e.target.value)} /></FormField>
          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" className="size-4 accent-primary" checked={online} onChange={(e) => setOnline(e.target.checked)} /> {t('marks.online')}
          </label>
        </>
      )}
    </FormDialog>
  )
}

function MarkSheetSection({ id, onClose }: { id: string; onClose: () => void }) {
  const sheet = useMarkSheet(id)
  if (!sheet.data) {
    return <p className="text-sm text-muted-foreground">…</p>
  }
  return <MarkSheetEditor key={sheet.dataUpdatedAt} sheet={sheet.data} onClose={onClose} />
}

type RowState = { kind: 'MARK' | 'ABSENT' | 'EXEMPT'; value: string; comment: string; dirty: boolean }

function MarkSheetEditor({ sheet, onClose }: { sheet: MarkSheet; onClose: () => void }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const a = sheet.assessment
  const competency = sheet.gradingType === 'COMPETENCY'
  const [rows, setRows] = useState<Record<string, RowState>>(() => Object.fromEntries(sheet.rows.map((r) => [r.studentId, {
    kind: r.status === 'ABSENT' ? 'ABSENT' : r.status === 'EXEMPT' ? 'EXEMPT' : 'MARK',
    value: competency ? (r.competencyGrade ?? '') : (r.marks !== undefined && r.marks !== null ? String(Number(r.marks)) : ''),
    comment: r.comment ?? '',
    dirty: false,
  }])))
  const update = (studentId: string, patch: Partial<RowState>) => setRows((all) => ({ ...all, [studentId]: { ...all[studentId], ...patch, dirty: true } }))
  const entries = (onlyDirty: boolean): MarkEntry[] => sheet.rows.filter((r) => r.eligible && (!onlyDirty || rows[r.studentId].dirty)).map((r) => {
    const row = rows[r.studentId]
    return {
      studentId: r.studentId,
      status: row.kind === 'MARK' ? 'DRAFT' : row.kind,
      marks: !competency && row.kind === 'MARK' && row.value !== '' ? Number(row.value) : null,
      competencyGrade: competency && row.kind === 'MARK' && row.value ? row.value : null,
      comment: row.comment.trim() || null,
    }
  })
  const max = Number(a.maximumMarks)
  const invalid = !competency && sheet.rows.some((r) => {
    const row = rows[r.studentId]
    return row.kind === 'MARK' && row.value !== '' && (Number(row.value) < 0 || Number(row.value) > max || Number.isNaN(Number(row.value)))
  })
  const save = useResultsMutation(() => assessmentsApi.saveMarks(a.id, entries(true)), 'marks.saved')
  const submit = useResultsMutation(async () => {
    const changed = entries(true)
    if (changed.length > 0) {
      await assessmentsApi.saveMarks(a.id, changed)
    }
    return assessmentsApi.submit(a.id)
  }, 'marks.sheetSubmitted')
  const reopen = useResultsMutation(() => assessmentsApi.reopen(a.id), 'marks.reopened')
  const dirty = Object.values(rows).some((r) => r.dirty)
  const filled = sheet.rows.filter((r) => r.eligible && (rows[r.studentId].kind !== 'MARK' || rows[r.studentId].value !== '')).length
  const eligible = sheet.rows.filter((r) => r.eligible).length
  const getSubmission = async (studentId: string, name?: string) => {
    try {
      saveBlob(await assessmentsApi.submission(a.id, studentId), name ?? 'submission')
    } catch (error) {
      toast.error(problemMessage(error, t('common.failed')))
    }
  }
  return (
    <section className="grid gap-3 rounded-xl border bg-card p-4">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <h3 className="text-lg font-semibold">{a.title}</h3>
          <p className="text-sm text-muted-foreground">{a.className} · {a.subjectName} · {t('marks.outOf', { max })} · {t('marks.progress', { filled, total: eligible })}</p>
        </div>
        <Button size="sm" variant="ghost" onClick={onClose}>{t('common.close')}</Button>
      </div>
      {sheet.lockReason && (
        <p className="flex items-center gap-2 rounded-md bg-muted px-3 py-2 text-sm"><Lock className="size-4" /> {t(`marks.lock.${sheet.lockReason}`)}</p>
      )}
      {a.examinationId && <p className="text-sm text-muted-foreground">{t('marks.paperHint')}</p>}
      <div className="min-w-0 overflow-x-auto rounded-lg border">
        <table className="w-full text-sm">
          <thead className="bg-muted/40 text-xs text-muted-foreground">
            <tr>
              <th className="px-2 py-2 text-left">{t('finance.student')}</th>
              <th className="px-2 py-2 text-left">{t('marks.entry')}</th>
              <th className="px-2 py-2 text-left">{competency ? t('results.grade') : t('marks.marks')}</th>
              <th className="hidden px-2 py-2 text-left md:table-cell">{t('marks.comment')}</th>
            </tr>
          </thead>
          <tbody>
            {sheet.rows.map((r) => {
              const row = rows[r.studentId]
              const disabled = !sheet.editable || !r.eligible
              const bad = !competency && row.kind === 'MARK' && row.value !== '' && (Number(row.value) > max || Number(row.value) < 0)
              return (
                <tr key={r.studentId} className="border-t align-top">
                  <td className="px-2 py-1.5">
                    <span className="font-medium">{r.studentName}</span>
                    <span className="block text-xs text-muted-foreground">{r.admissionNumber}{r.examinationNumber ? ` · ${r.examinationNumber}` : ''}</span>
                    {!r.eligible && <Badge variant="outline" className="mt-0.5">{t('marks.noNumber')}</Badge>}
                    {r.submissionName && (
                      <button type="button" className="mt-0.5 flex items-center gap-1 text-xs text-primary hover:underline" onClick={() => getSubmission(r.studentId, r.submissionName)}>
                        <Download className="size-3" /> {r.submissionName}
                      </button>
                    )}
                  </td>
                  <td className="px-2 py-1.5">
                    <Select aria-label={t('marks.entry')} className="w-28" value={row.kind} disabled={disabled}
                            onChange={(e) => update(r.studentId, { kind: e.target.value as RowState['kind'] })}>
                      <option value="MARK">{competency ? t('marks.kind.GRADE') : t('marks.kind.MARK')}</option>
                      <option value="ABSENT">{t('marks.kind.ABSENT')}</option>
                      <option value="EXEMPT">{t('marks.kind.EXEMPT')}</option>
                    </Select>
                  </td>
                  <td className="px-2 py-1.5">
                    {row.kind === 'MARK' && (competency ? (
                      <Select aria-label={t('results.grade')} className="w-44" value={row.value} disabled={disabled} onChange={(e) => update(r.studentId, { value: e.target.value })}>
                        <option value="">—</option>
                        {sheet.competencyGrades.map((g) => <option key={g} value={g}>{t(`marks.competency.${g}`, { defaultValue: g })}</option>)}
                      </Select>
                    ) : (
                      <Input aria-label={t('marks.marks')} aria-invalid={bad} className={`w-24 ${bad ? 'border-destructive' : ''}`} type="number" inputMode="decimal"
                             min="0" max={max} step="0.5" value={row.value} disabled={disabled} onChange={(e) => update(r.studentId, { value: e.target.value })} />
                    ))}
                  </td>
                  <td className="hidden px-2 py-1.5 md:table-cell">
                    <Input aria-label={t('marks.comment')} value={row.comment} disabled={disabled} onChange={(e) => update(r.studentId, { comment: e.target.value })} />
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>
      {invalid && <p className="text-sm text-destructive">{t('marks.outOfRange', { max })}</p>}
      <div className="flex flex-wrap justify-end gap-2">
        {sheet.lockReason === 'SUBMITTED' && can(Permissions.EXAMINATION_MANAGE) && (
          <Button variant="outline" disabled={reopen.isPending} onClick={() => reopen.mutate(undefined)}><Unlock /> {t('marks.reopen')}</Button>
        )}
        {sheet.editable && (
          <>
            <Button variant="outline" disabled={!dirty || invalid || save.isPending} onClick={() => save.mutate(undefined)}><Save /> {t('marks.saveDraft')}</Button>
            <Button disabled={invalid || submit.isPending} onClick={() => { if (window.confirm(t('marks.submitConfirm'))) submit.mutate(undefined) }}>
              <Send /> {t('marks.submit')}
            </Button>
          </>
        )}
      </div>
    </section>
  )
}
