import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { CheckCircle2, Calculator, FileDown, FileSpreadsheet, Megaphone, Undo2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { SimpleTable } from '@/components/ui/simple-table'
import { Textarea } from '@/components/ui/textarea'
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDateTime } from '@/core/utils/format'
import { toast } from '@/core/hooks/useToast'
import { openPdf } from '@/features/finance/api/financeApi'
import { resultsApi, saveBlob } from '../api/resultsApi'
import { useBroadsheet, useReportCard, useResultsMutation, useResultsOverview } from '../hooks/useResultsQueries'
import type { ClassResults, CommentType, Examination, ResultsStatus } from '../types'

const STATUS_VARIANT: Record<ResultsStatus, 'default' | 'secondary' | 'destructive' | 'success' | 'outline'> = {
  NONE: 'outline', DRAFT: 'secondary', MIXED: 'secondary', APPROVED: 'default', REJECTED: 'destructive', PUBLISHED: 'success',
}

export function ResultsStatusBadge({ status }: { status: ResultsStatus }) {
  const { t } = useTranslation()
  return <Badge variant={STATUS_VARIANT[status]}>{t(`results.status.${status}`)}</Badge>
}

const num = (value: unknown) => (value === undefined || value === null || value === '' ? '—' : String(Number(value)))

/** Compute → review per class (broadsheet) → approve or send back → publish the whole examination. */
export function ExamResultsTab({ exam }: { exam: Examination }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const overview = useResultsOverview(exam.id)
  const [classId, setClassId] = useState<string>()
  const [rejecting, setRejecting] = useState<ClassResults | null>(null)
  const [warnings, setWarnings] = useState<string[]>([])
  const compute = useResultsMutation(() => resultsApi.compute(exam.id), 'results.computed')
  const approve = useResultsMutation((id: string) => resultsApi.approve(exam.id, id), 'results.approved')
  const publish = useResultsMutation(() => resultsApi.publish(exam.id), 'results.published')
  const canCompute = can(Permissions.EXAMINATION_MANAGE) || can(Permissions.RESULTS_APPROVE)
  const data = overview.data
  return (
    <div className="grid gap-4">
      <section className="grid gap-3 rounded-xl border bg-card p-4">
        <p className="text-sm text-muted-foreground">{t('results.flow')}</p>
        <div className="flex flex-wrap gap-2">
          {canCompute && (
            <Button disabled={!data?.canCompute || compute.isPending}
                    onClick={async () => {
                      const r = await compute.mutateAsync(undefined)
                      setWarnings(r.warnings)
                      toast.success(t('results.computedCount', { students: r.students, classes: r.classes }))
                    }}>
              <Calculator /> {t('results.compute')}
            </Button>
          )}
          {can(Permissions.RESULTS_PUBLISH) && (
            <Button variant={data?.canPublish ? 'default' : 'outline'} disabled={!data?.canPublish || publish.isPending}
                    onClick={() => { if (window.confirm(t('results.publishConfirm'))) publish.mutate(undefined) }}>
              <Megaphone /> {t('results.publish')}
            </Button>
          )}
        </div>
        {data && !data.canCompute && data.examinationStatus !== 'RESULTS_PUBLISHED' && data.examinationStatus !== 'CLOSED' && (
          <p className="text-sm text-muted-foreground">{t('results.computeWhen')}</p>
        )}
        {warnings.length > 0 && (
          <ul className="grid gap-1 rounded-md bg-amber-50 p-3 text-sm text-amber-900 dark:bg-amber-950/30 dark:text-amber-200">
            {warnings.map((w) => <li key={w}>{w}</li>)}
          </ul>
        )}
      </section>
      <SimpleTable rows={data?.classes} loading={overview.isLoading} rowKey={(c) => c.classId} empty={t('results.noClasses')}
        columns={[
          { key: 'c', header: t('finance.class'), cell: (c) => (
            <button type="button" className="text-left font-medium text-primary hover:underline" onClick={() => setClassId(c.classId)}>
              {c.className}<span className="block text-xs font-normal text-muted-foreground">{c.gradeLevelName}</span>
            </button>
          ) },
          { key: 'p', header: t('results.papers'), cell: (c) => (
            <span className={c.papersSubmitted < c.papers ? 'text-amber-700 dark:text-amber-300' : ''}>{c.papersSubmitted}/{c.papers}</span>
          ) },
          { key: 'n', header: t('results.students'), className: 'text-right', cell: (c) => c.students },
          { key: 'a', header: t('results.average'), className: 'text-right', cell: (c) => num(c.average) },
          { key: 's', header: t('results.statusLabel'), cell: (c) => (
            <span className="grid gap-0.5">
              <ResultsStatusBadge status={c.status} />
              {c.rejectionReason && c.status === 'REJECTED' && <span className="text-xs text-destructive">{c.rejectionReason}</span>}
              {c.approvedAt && c.status === 'APPROVED' && <span className="text-xs text-muted-foreground">{formatDateTime(c.approvedAt)}</span>}
            </span>
          ) },
          { key: 'x', header: '', className: 'text-right', cell: (c) => (
            <span className="flex flex-wrap justify-end gap-1">
              {can(Permissions.RESULTS_APPROVE) && c.status === 'DRAFT' && (
                <Button size="sm" disabled={approve.isPending} onClick={() => approve.mutate(c.classId)}><CheckCircle2 /> {t('results.approve')}</Button>
              )}
              {can(Permissions.RESULTS_APPROVE) && (c.status === 'DRAFT' || c.status === 'APPROVED') && (
                <Button size="sm" variant="ghost" onClick={() => setRejecting(c)}><Undo2 /> {t('results.reject')}</Button>
              )}
            </span>
          ) },
        ]} />
      {classId && <BroadsheetPanel exam={exam} classId={classId} onClose={() => setClassId(undefined)} />}
      {rejecting && <RejectDialog exam={exam} target={rejecting} onClose={() => setRejecting(null)} />}
    </div>
  )
}

function RejectDialog({ exam, target, onClose }: { exam: Examination; target: ClassResults; onClose: () => void }) {
  const { t } = useTranslation()
  const [reason, setReason] = useState('')
  const reject = useResultsMutation(() => resultsApi.reject(exam.id, target.classId, reason.trim()), 'results.rejected')
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('results.rejectTitle', { className: target.className })}
                description={t('results.rejectHint')} submitLabel={t('results.reject')} pending={reject.isPending}
                error={reject.isError ? problemMessage(reject.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (reason.trim().length < 3) return; await reject.mutateAsync(undefined); onClose() }}>
      <FormField id="rjReason" label={t('finance.reason')}><Textarea id="rjReason" rows={3} value={reason} onChange={(e) => setReason(e.target.value)} /></FormField>
    </FormDialog>
  )
}

function BroadsheetPanel({ exam, classId, onClose }: { exam: Examination; classId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const sheet = useBroadsheet(exam.id, classId)
  const [card, setCard] = useState<string>()
  const [busy, setBusy] = useState(false)
  const data = sheet.data
  const percentage = data?.gradingType !== 'COMPETENCY'
  const download = async (kind: 'pdf' | 'xlsx') => {
    setBusy(true)
    try {
      if (kind === 'pdf') {
        openPdf(await resultsApi.classPdf(exam.id, classId), `report-cards-${data?.className ?? 'class'}.pdf`)
      } else {
        saveBlob(await resultsApi.broadsheetExcel(exam.id, classId), `broadsheet-${data?.className ?? 'class'}.xlsx`)
      }
    } catch (error) {
      toast.error(problemMessage(error, t('common.failed')))
    } finally {
      setBusy(false)
    }
  }
  return (
    <section className="grid gap-3 rounded-xl border bg-card p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h3 className="text-lg font-semibold">{t('results.broadsheet', { className: data?.className ?? '' })}</h3>
          {data && <p className="text-sm text-muted-foreground">{t('results.classAverage')}: {num(data.classAverage)} · <ResultsStatusBadge status={data.status} /></p>}
        </div>
        <div className="flex flex-wrap gap-2">
          <Button size="sm" variant="outline" disabled={busy || !data?.rows.length} onClick={() => download('pdf')}><FileDown /> {t('results.classPdf')}</Button>
          <Button size="sm" variant="outline" disabled={busy || !data?.rows.length} onClick={() => download('xlsx')}><FileSpreadsheet /> {t('results.excel')}</Button>
          <Button size="sm" variant="ghost" onClick={onClose}>{t('common.close')}</Button>
        </div>
      </div>
      {sheet.isLoading && <p className="text-sm text-muted-foreground">…</p>}
      {data && data.rows.length === 0 && <p className="text-sm text-muted-foreground">{t('results.noResults')}</p>}
      {data && data.rows.length > 0 && (
        <div className="min-w-0 overflow-x-auto rounded-lg border">
          <table className="w-full text-sm">
            <thead className="bg-muted/40 text-xs text-muted-foreground">
              <tr>
                <th className="px-2 py-2 text-left">#</th>
                <th className="sticky left-0 bg-muted px-2 py-2 text-left">{t('finance.student')}</th>
                {data.subjects.map((s) => <th key={s.subjectId} className="px-2 py-2 text-center" title={s.name}>{s.code}</th>)}
                {percentage && <th className="px-2 py-2 text-right">{t('results.average')}</th>}
                <th className="px-2 py-2 text-center">{t('results.grade')}</th>
                {percentage && <th className="px-2 py-2 text-center">{t('results.points')}</th>}
                {percentage && <th className="px-2 py-2 text-center">{t('results.division')}</th>}
              </tr>
            </thead>
            <tbody>
              {data.rows.map((r) => (
                <tr key={r.studentId} className="border-t hover:bg-muted/30">
                  <td className="px-2 py-1.5 tabular-nums">{r.position ?? '—'}</td>
                  <td className="sticky left-0 bg-card px-2 py-1.5">
                    <button type="button" className="text-left font-medium text-primary hover:underline" onClick={() => setCard(r.reportCardId)}>{r.studentName}</button>
                    <span className="block text-xs text-muted-foreground">{r.admissionNumber}</span>
                  </td>
                  {data.subjects.map((s) => {
                    const c = r.cells[s.subjectId]
                    return (
                      <td key={s.subjectId} className="px-2 py-1.5 text-center tabular-nums">
                        {c ? <>{percentage && <span>{num(c.percentage)} </span>}<span className="font-semibold">{c.grade}</span></> : '—'}
                      </td>
                    )
                  })}
                  {percentage && <td className="px-2 py-1.5 text-right font-medium tabular-nums">{num(r.average)}</td>}
                  <td className="px-2 py-1.5 text-center font-semibold">{r.grade ?? '—'}</td>
                  {percentage && <td className="px-2 py-1.5 text-center tabular-nums">{num(r.totalPoints)}</td>}
                  {percentage && <td className="px-2 py-1.5 text-center">{r.division ?? '—'}</td>}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && (Object.keys(data.gradeCounts).length > 0 || Object.keys(data.divisionCounts).length > 0) && (
        <div className="flex flex-wrap gap-2 text-xs">
          {Object.entries(data.gradeCounts).map(([g, n]) => <Badge key={`g${g}`} variant="outline">{t('results.grade')} {g}: {n}</Badge>)}
          {Object.entries(data.divisionCounts).map(([d, n]) => <Badge key={`d${d}`} variant="outline">{t('results.division')} {d}: {n}</Badge>)}
        </div>
      )}
      {card && <ReportCardDialog id={card} onClose={() => setCard(undefined)} />}
    </section>
  )
}

/** Report card preview with comments and the PDF. */
export function ReportCardDialog({ id, onClose }: { id: string; onClose: () => void }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const card = useReportCard(id)
  const [busy, setBusy] = useState(false)
  const c = card.data
  const percentage = c?.gradingType !== 'COMPETENCY'
  const pdf = async () => {
    setBusy(true)
    try {
      openPdf(await resultsApi.reportCardPdf(id), `report-card-${c?.admissionNumber ?? 'student'}.pdf`)
    } catch (error) {
      toast.error(problemMessage(error, t('common.failed')))
    } finally {
      setBusy(false)
    }
  }
  const commentOf = (type: CommentType) => c?.comments.find((x) => x.type === type && !x.subjectId)?.text ?? ''
  const editable = c && c.status !== 'PUBLISHED'
  return (
    <Dialog open onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="max-h-[90svh] max-w-2xl overflow-y-auto">
        <DialogHeader>
          <DialogTitle>{c ? `${c.studentName} · ${c.examinationName}` : t('results.reportCard')}</DialogTitle>
        </DialogHeader>
        {!c && <p className="text-sm text-muted-foreground">…</p>}
        {c && (
          <div className="grid gap-4 text-sm">
            <div className="flex flex-wrap items-center gap-2 text-muted-foreground">
              <span>{c.admissionNumber}</span>·<span>{c.className}</span>·<span>{c.termName}</span><ResultsStatusBadge status={c.status} />
            </div>
            <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
              {percentage && <Stat label={t('results.average')} value={num(c.average)} />}
              <Stat label={t('results.grade')} value={c.grade ?? '—'} />
              {c.division && <Stat label={t('results.division')} value={c.division} />}
              {c.totalPoints !== undefined && c.totalPoints !== null && <Stat label={t('results.points')} value={num(c.totalPoints)} />}
              {c.classPosition && <Stat label={t('results.classPosition')} value={`${c.classPosition}/${c.classSize}`} />}
              {c.gradeLevelPosition && <Stat label={t('results.gradePosition')} value={`${c.gradeLevelPosition}/${c.gradeLevelSize}`} />}
              <Stat label={t('results.attendance')} value={t('results.days', { present: c.daysPresent, absent: c.daysAbsent })} />
            </div>
            <div className="min-w-0 overflow-x-auto rounded-lg border">
              <table className="w-full">
                <thead className="bg-muted/40 text-xs text-muted-foreground">
                  <tr>
                    <th className="px-2 py-2 text-left">{t('exams.papers.subject')}</th>
                    {percentage && <th className="px-2 py-2 text-right">%</th>}
                    <th className="px-2 py-2 text-center">{t('results.grade')}</th>
                    {c.classPosition && <th className="px-2 py-2 text-center">{t('results.position')}</th>}
                    <th className="px-2 py-2 text-left">{t('results.remarks')}</th>
                  </tr>
                </thead>
                <tbody>
                  {c.subjectLines.map((s) => (
                    <tr key={s.subjectId} className="border-t">
                      <td className="px-2 py-1.5 font-medium">{s.subjectName}</td>
                      {percentage && <td className="px-2 py-1.5 text-right tabular-nums">{num(s.percentage)}</td>}
                      <td className="px-2 py-1.5 text-center font-semibold">{s.grade}</td>
                      {c.classPosition && <td className="px-2 py-1.5 text-center">{s.position ?? '—'}</td>}
                      <td className="px-2 py-1.5">{s.remarks}{s.teacherComment ? ` — ${s.teacherComment}` : ''}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <CommentBox id={id} type="CLASS_TEACHER" label={t('results.comment.CLASS_TEACHER')} initial={commentOf('CLASS_TEACHER')}
                        editable={Boolean(editable) && (can(Permissions.EXAMINATION_MANAGE) || can(Permissions.MARKS_ENTER))} />
            <CommentBox id={id} type="HEAD_TEACHER" label={t('results.comment.HEAD_TEACHER')} initial={commentOf('HEAD_TEACHER')}
                        editable={Boolean(editable) && can(Permissions.RESULTS_APPROVE)} />
            <div className="flex justify-end">
              <Button variant="outline" disabled={busy} onClick={pdf}><FileDown /> {t('results.pdf')}</Button>
            </div>
          </div>
        )}
      </DialogContent>
    </Dialog>
  )
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-lg border p-2">
      <div className="text-xs text-muted-foreground">{label}</div>
      <div className="text-base font-semibold">{value}</div>
    </div>
  )
}

function CommentBox({ id, type, label, initial, editable }: { id: string; type: CommentType; label: string; initial: string; editable: boolean }) {
  const { t } = useTranslation()
  const [text, setText] = useState(initial)
  const save = useResultsMutation(() => resultsApi.comment(id, { type, text: text.trim() }), 'results.commentSaved')
  if (!editable) {
    return initial ? <div className="grid gap-1"><span className="text-xs text-muted-foreground">{label}</span><p>{initial}</p></div> : null
  }
  return (
    <div className="grid gap-1">
      <label htmlFor={`cm-${type}`} className="text-xs text-muted-foreground">{label}</label>
      <Textarea id={`cm-${type}`} rows={2} value={text} onChange={(e) => setText(e.target.value)} />
      <Button size="sm" variant="outline" className="justify-self-end" disabled={save.isPending || text === initial} onClick={() => save.mutate(undefined)}>
        {t('common.save')}
      </Button>
    </div>
  )
}
