import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ArrowRight, BadgeCheck, Pencil, Plus, RefreshCw, Search, ShieldAlert, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { Tabs } from '@/components/ui/tabs'
import { Textarea } from '@/components/ui/textarea'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { PageHeader } from '@/components/forms/PageHeader'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate, formatDateTime } from '@/core/utils/format'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { useAcademicYears, useClasses, useEducationLevels } from '@/features/school/hooks/useSchoolQueries'
import { useDefaultYearId } from '@/features/students/hooks/useDefaultYearId'
import { Money, Pager } from '@/features/finance/components/FinanceUi'
import { examinationsApi } from '../api/examinationsApi'
import { useCandidates, useExaminationMutation, useExaminations, useReviewQueue } from '../hooks/useExaminationQueries'
import { ExamPapersTab } from '../components/ExamPapersTab'
import { ExamResultsTab } from '../components/ExamResultsTab'
import { GradingTab } from '../components/GradingTab'
import { EXAMINATION_TYPES, type Candidate, type CandidateFilter, type Examination, type ExaminationType } from '../types'

export default function ExaminationsPage() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  useDocumentTitle(t('nav.examinations'))
  const yearId = useDefaultYearId()
  const exams = useExaminations(yearId)
  const review = useReviewQueue()
  const [selected, setSelected] = useState<string>()
  const [dialog, setDialog] = useState<Examination | 'add' | null>(null)
  const [page, setPage] = useState<'exams' | 'grading'>('exams')
  const exam = exams.data?.find((x) => x.id === selected) ?? exams.data?.[0]
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.examinations')} description={t('exams.intro')}
                  actions={page === 'exams' && can(Permissions.EXAMINATION_MANAGE) && <Button onClick={() => setDialog('add')}><Plus /> {t('exams.add')}</Button>} />
      <SchoolRequired>
        <Tabs items={[{ value: 'exams', label: t('exams.tabs.exams') }, { value: 'grading', label: t('exams.tabs.grading') }]} value={page} onChange={setPage} />
        {page === 'grading' && <GradingTab />}
        {page === 'exams' && <>
        {(review.data?.length ?? 0) > 0 && <ReviewQueue />}
        {exams.data?.length === 0 && <p className="rounded-xl border bg-card p-6 text-center text-sm text-muted-foreground">{t('exams.empty')}</p>}
        {exams.data && exams.data.length > 0 && (
          <div className="flex flex-wrap gap-2">
            {exams.data.map((x) => (
              <button key={x.id} type="button" onClick={() => setSelected(x.id)}
                      className={`rounded-lg border px-3 py-2 text-left text-sm ${exam?.id === x.id ? 'border-primary bg-primary/5' : 'bg-card hover:bg-muted'}`}>
                <span className="font-medium">{x.name}</span>
                <span className="block text-xs text-muted-foreground">{x.termName} · {t(`exams.status.${x.status}`)}</span>
              </button>
            ))}
          </div>
        )}
        {exam && <ExamDetail key={exam.id} exam={exam} onEdit={() => setDialog(exam)} />}
        </>}
        {dialog && yearId && <ExamDialog exam={dialog === 'add' ? undefined : dialog} yearId={yearId} onClose={() => setDialog(null)} />}
      </SchoolRequired>
    </div>
  )
}

function ExamDetail({ exam, onEdit }: { exam: Examination; onEdit: () => void }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const move = useExaminationMutation(() => examinationsApi.setStatus(exam.id, exam.nextStatus!), 'exams.statusChanged')
  const reevaluate = useExaminationMutation(() => examinationsApi.reevaluate(exam.id), 'exams.reevaluated')
  const remove = useExaminationMutation(() => examinationsApi.remove(exam.id), 'common.deleted')
  const [editingRules, setEditingRules] = useState(false)
  const [tab, setTab] = useState<'candidates' | 'papers' | 'results'>('candidates')
  return (
    <div className="grid gap-4">
      <section className="grid gap-3 rounded-xl border bg-card p-4">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h3 className="text-lg font-semibold">{exam.name}</h3>
            <p className="text-sm text-muted-foreground">{t(`exams.type.${exam.type}`)} · {exam.termName}{exam.startDate ? ` · ${formatDate(exam.startDate)} – ${formatDate(exam.endDate)}` : ''}</p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Badge variant={exam.issuesNumbers ? 'success' : 'secondary'}>{t(`exams.status.${exam.status}`)}</Badge>
            <span className="text-sm text-muted-foreground">{t('exams.numbersIssued', { count: exam.numbersIssued })}</span>
          </div>
        </div>
        <div className="flex flex-wrap gap-2">
          {can(Permissions.EXAMINATION_MANAGE) && exam.nextStatus && (
            <Button disabled={move.isPending} onClick={() => move.mutate(undefined)}><ArrowRight /> {t(`exams.moveTo.${exam.nextStatus}`)}</Button>
          )}
          {exam.issuesNumbers && (can(Permissions.EXAMINATION_CLEARANCE_MANAGE) || can(Permissions.EXAMINATION_NUMBER_OVERRIDE)) && (
            <Button variant="outline" disabled={reevaluate.isPending} onClick={() => reevaluate.mutate(undefined)}><RefreshCw /> {t('exams.reevaluate')}</Button>
          )}
          {can(Permissions.EXAMINATION_MANAGE) && exam.status !== 'CLOSED' && <Button variant="ghost" onClick={onEdit}><Pencil /> {t('common.edit')}</Button>}
          {can(Permissions.EXAMINATION_MANAGE) && exam.status === 'PLANNED' && exam.numbersIssued === 0 && (
            <Button variant="ghost" onClick={() => remove.mutate(undefined)}><Trash2 /> {t('common.delete')}</Button>
          )}
        </div>
        {exam.status === 'PLANNED' && <p className="text-sm text-muted-foreground">{t('exams.plannedHint')}</p>}
        <div className="grid gap-2">
          <div className="flex items-center justify-between gap-2">
            <h4 className="font-medium">{t('exams.rules.title')}</h4>
            {can(Permissions.EXAMINATION_CLEARANCE_MANAGE) && exam.status !== 'CLOSED' && <Button size="sm" variant="ghost" onClick={() => setEditingRules(true)}><Pencil /> {t('exams.rules.edit')}</Button>}
          </div>
          <ul className="grid gap-1 text-sm">
            {exam.clearanceRules.length === 0 && <li className="text-muted-foreground">{t('exams.rules.none')}</li>}
            {exam.clearanceRules.map((r) => (
              <li key={r.id ?? 'general'} className="rounded-md bg-muted/40 px-3 py-1.5">
                <span className="font-medium">{r.gradeLevelName ?? t('exams.rules.general')}</span>: {t('exams.rules.describe', { percent: Number(r.minimumPercentPaid) })}
                {r.includeArrears ? ` ${t('exams.rules.withArrears')}` : ` ${t('exams.rules.withoutArrears')}`}
              </li>
            ))}
          </ul>
        </div>
      </section>
      <Tabs items={[
        { value: 'candidates', label: t('exams.tabs.candidates') },
        { value: 'papers', label: t('exams.tabs.papers') },
        { value: 'results', label: t('exams.tabs.results') },
      ]} value={tab} onChange={setTab} />
      {tab === 'candidates' && <Candidates exam={exam} />}
      {tab === 'papers' && <ExamPapersTab exam={exam} />}
      {tab === 'results' && <ExamResultsTab exam={exam} />}
      {editingRules && <RulesDialog exam={exam} onClose={() => setEditingRules(false)} />}
    </div>
  )
}

function Candidates({ exam }: { exam: Examination }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const classes = useClasses(exam.academicYearId)
  const [filter, setFilter] = useState<CandidateFilter>('ALL')
  const [classId, setClassId] = useState('')
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const [override, setOverride] = useState<Candidate | null>(null)
  const list = useCandidates(exam.id, { filter, classId: classId || undefined, q: q.trim() || undefined, page, size: 25 })
  return (
    <section className="grid gap-3">
      <h3 className="text-lg font-semibold">{t('exams.candidates')}</h3>
      <div className="flex flex-wrap gap-2">
        <div className="relative min-w-48 flex-1">
          <Search className="pointer-events-none absolute left-2.5 top-2.5 size-4 text-muted-foreground" />
          <Input className="pl-8" aria-label={t('exams.search')} placeholder={t('exams.search')} value={q} onChange={(e) => { setQ(e.target.value); setPage(0) }} />
        </div>
        <Select aria-label={t('finance.class')} className="w-40" value={classId} onChange={(e) => { setClassId(e.target.value); setPage(0) }}>
          <option value="">{t('finance.allClasses')}</option>
          {classes.data?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </Select>
        <Select aria-label={t('exams.show')} className="w-48" value={filter} onChange={(e) => { setFilter(e.target.value as CandidateFilter); setPage(0) }}>
          {(['ALL', 'WITH_NUMBER', 'WITHOUT_NUMBER', 'REVIEW'] as const).map((f) => <option key={f} value={f}>{t(`exams.filter.${f}`)}</option>)}
        </Select>
      </div>
      <SimpleTable rows={list.data?.content} loading={list.isLoading} rowKey={(c) => c.studentId} empty={t('exams.noCandidates')}
        columns={[
          { key: 's', header: t('finance.student'), cell: (c) => <span className="font-medium">{c.studentName}<span className="block text-xs font-normal text-muted-foreground">{c.admissionNumber} · {c.className}</span></span> },
          { key: 'f', header: t('exams.fees'), cell: (c) => (
            <span>
              <span className={c.cleared ? 'font-medium text-success' : 'font-medium'}>{c.paidPercent !== undefined ? `${Number(c.paidPercent)}%` : '—'}</span>
              {c.requiredPercent !== undefined && <span className="text-muted-foreground"> / {Number(c.requiredPercent)}%</span>}
              <span className="block text-xs text-muted-foreground">{t('finance.paid')} <Money value={c.paid} /> {t('exams.of')} <Money value={Number(c.billed ?? 0) + Number(c.arrears ?? 0)} /></span>
            </span>
          ) },
          { key: 'n', header: t('exams.number'), cell: (c) => !c.number ? <span className="text-muted-foreground">—</span> : (
            <span className="grid gap-0.5">
              <span className={`font-mono text-xs ${c.number.status === 'CANCELLED' ? 'line-through text-muted-foreground' : ''}`}>{c.number.examinationNumber}</span>
              <span className="flex flex-wrap gap-1">
                {c.number.issuedVia === 'MANUAL_OVERRIDE' && <Badge variant="outline" title={c.number.overrideReason}>{t('exams.override')}</Badge>}
                {c.number.reviewRequired && <Badge variant="destructive">{t('exams.needsReview')}</Badge>}
                {c.number.status === 'CANCELLED' && <Badge variant="secondary">{t('exams.cancelled')}</Badge>}
              </span>
            </span>
          ) },
          { key: 'a', header: '', className: 'text-right', cell: (c) => exam.issuesNumbers && can(Permissions.EXAMINATION_NUMBER_OVERRIDE) && (!c.number || c.number.status === 'CANCELLED') && (
            <Button size="sm" variant="outline" onClick={() => setOverride(c)}><BadgeCheck /> {t('exams.issueOverride')}</Button>
          ) },
        ]} />
      {list.data && <Pager page={page} totalPages={list.data.totalPages} total={list.data.totalElements} onChange={setPage} />}
      {override && <OverrideDialog exam={exam} candidate={override} onClose={() => setOverride(null)} />}
    </section>
  )
}

function OverrideDialog({ exam, candidate, onClose }: { exam: Examination; candidate: Candidate; onClose: () => void }) {
  const { t } = useTranslation()
  const [reason, setReason] = useState('')
  const save = useExaminationMutation(() => examinationsApi.override(exam.id, candidate.studentId, reason.trim()), 'exams.overrideIssued')
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('exams.overrideTitle')}
                description={t('exams.overrideHint', { student: candidate.studentName, percent: candidate.paidPercent !== undefined ? Number(candidate.paidPercent) : 0 })}
                submitLabel={t('exams.issueOverride')} pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (reason.trim().length < 5) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="ovReason" label={t('finance.reason')} hint={t('exams.overrideReasonHint')}>
        <Textarea id="ovReason" rows={3} value={reason} onChange={(e) => setReason(e.target.value)} />
      </FormField>
    </FormDialog>
  )
}

function ReviewQueue() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const review = useReviewQueue()
  const [cancelling, setCancelling] = useState<string | null>(null)
  const [reason, setReason] = useState('')
  const keep = useExaminationMutation((id: string) => examinationsApi.review(id, 'KEEP'), 'exams.kept')
  const cancel = useExaminationMutation(({ id, why }: { id: string; why: string }) => examinationsApi.review(id, 'CANCEL', why), 'exams.numberCancelled')
  return (
    <section className="grid gap-2 rounded-xl border border-amber-300 bg-amber-50 p-4 dark:border-amber-700 dark:bg-amber-950/30">
      <h3 className="flex items-center gap-2 font-semibold"><ShieldAlert className="size-5" /> {t('exams.reviewTitle', { count: review.data?.length ?? 0 })}</h3>
      <p className="text-sm text-muted-foreground">{t('exams.reviewHint')}</p>
      <ul className="grid gap-2">
        {review.data?.map((n) => (
          <li key={n.id} className="flex flex-wrap items-center justify-between gap-2 text-sm">
            <span><span className="font-medium">{n.studentName}</span> · <span className="font-mono text-xs">{n.examinationNumber}</span> · {n.examinationName}
              <span className="block text-muted-foreground">{n.reviewReason} ({formatDateTime(n.issuedAt)})</span></span>
            {can(Permissions.EXAMINATION_NUMBER_OVERRIDE) && (
              <span className="flex gap-1">
                <Button size="sm" variant="outline" onClick={() => keep.mutate(n.id)}>{t('exams.keep')}</Button>
                <Button size="sm" variant="destructive" onClick={() => { setCancelling(n.id); setReason('') }}>{t('exams.cancelNumber')}</Button>
              </span>
            )}
          </li>
        ))}
      </ul>
      {cancelling && (
        <FormDialog open onOpenChange={(o) => !o && setCancelling(null)} title={t('exams.cancelNumber')} pending={cancel.isPending}
                    error={cancel.isError ? problemMessage(cancel.error, t('common.failed')) : null}
                    onSubmit={async (e) => { e.preventDefault(); if (reason.trim().length < 5) return; await cancel.mutateAsync({ id: cancelling, why: reason.trim() }); setCancelling(null) }}>
          <FormField id="cnReason" label={t('finance.reason')}><Textarea id="cnReason" rows={2} value={reason} onChange={(e) => setReason(e.target.value)} /></FormField>
        </FormDialog>
      )}
    </section>
  )
}

function ExamDialog({ exam, yearId, onClose }: { exam?: Examination; yearId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const years = useAcademicYears()
  const year = years.data?.find((y) => y.id === yearId)
  const [termId, setTermId] = useState(exam?.termId ?? year?.terms.find((x) => x.status === 'ACTIVE')?.id ?? year?.terms[0]?.id ?? '')
  const [name, setName] = useState(exam?.name ?? '')
  const [type, setType] = useState<ExaminationType>(exam?.type ?? 'TERMINAL')
  const [start, setStart] = useState(exam?.startDate ?? '')
  const [end, setEnd] = useState(exam?.endDate ?? '')
  const save = useExaminationMutation(() => {
    const body = { termId, name: name.trim(), type, startDate: start || undefined, endDate: end || undefined }
    return exam ? examinationsApi.update(exam.id, body) : examinationsApi.create(body)
  })
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={exam ? t('exams.edit') : t('exams.add')} description={exam ? undefined : t('exams.addHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!name.trim() || !termId) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="exName" label={t('finance.name')}><Input id="exName" value={name} placeholder={t('exams.nameExample')} onChange={(e) => setName(e.target.value)} /></FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="exTerm" label={t('finance.term')}>
          <Select id="exTerm" value={termId} disabled={Boolean(exam)} onChange={(e) => setTermId(e.target.value)}>
            {year?.terms.map((x) => <option key={x.id} value={x.id}>{x.name}</option>)}
          </Select>
        </FormField>
        <FormField id="exType" label={t('exams.typeLabel')}>
          <Select id="exType" value={type} onChange={(e) => setType(e.target.value as ExaminationType)}>
            {EXAMINATION_TYPES.map((x) => <option key={x} value={x}>{t(`exams.type.${x}`)}</option>)}
          </Select>
        </FormField>
        <FormField id="exStart" label={t('finance.from')}><Input id="exStart" type="date" value={start} onChange={(e) => setStart(e.target.value)} /></FormField>
        <FormField id="exEnd" label={t('finance.to')}><Input id="exEnd" type="date" value={end} onChange={(e) => setEnd(e.target.value)} /></FormField>
      </div>
    </FormDialog>
  )
}

interface RuleRow { key: string; gradeLevelId: string; percent: string; arrears: boolean }

function RulesDialog({ exam, onClose }: { exam: Examination; onClose: () => void }) {
  const { t } = useTranslation()
  const levels = useEducationLevels()
  const grades = (levels.data ?? []).flatMap((l) => l.gradeLevels ?? [])
  const [rows, setRows] = useState<RuleRow[]>(() => exam.clearanceRules.map((r, i) => ({
    key: String(i), gradeLevelId: r.gradeLevelId ?? '', percent: String(Number(r.minimumPercentPaid)), arrears: r.includeArrears,
  })))
  const save = useExaminationMutation(() => examinationsApi.setRules(exam.id, rows.map((r) => ({
    gradeLevelId: r.gradeLevelId || undefined, minimumPercentPaid: Number(r.percent), includeArrears: r.arrears,
  }))), 'exams.rules.saved')
  const update = (key: string, patch: Partial<RuleRow>) => setRows((all) => all.map((r) => (r.key === key ? { ...r, ...patch } : r)))
  const valid = rows.every((r) => r.percent !== '' && Number(r.percent) >= 0 && Number(r.percent) <= 100)
  return (
    <FormDialog open wide onOpenChange={(o) => !o && onClose()} title={t('exams.rules.edit')} description={t('exams.rules.hint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      {rows.map((r) => (
        <div key={r.key} className="grid grid-cols-[1fr_6rem_auto] items-center gap-2 sm:grid-cols-[1fr_7rem_auto_auto]">
          <Select aria-label={t('finance.gradeLevel')} value={r.gradeLevelId} onChange={(e) => update(r.key, { gradeLevelId: e.target.value })}>
            <option value="">{t('exams.rules.general')}</option>
            {grades.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
          </Select>
          <Input aria-label={t('exams.rules.minimum')} type="number" min="0" max="100" value={r.percent} onChange={(e) => update(r.key, { percent: e.target.value })} />
          <label className="flex items-center gap-1 text-sm"><input type="checkbox" className="size-4 accent-primary" checked={r.arrears} onChange={(e) => update(r.key, { arrears: e.target.checked })} /> {t('exams.rules.arrears')}</label>
          <Button type="button" size="icon" variant="ghost" aria-label={t('common.remove')} onClick={() => setRows((all) => all.filter((x) => x.key !== r.key))}><Trash2 /></Button>
        </div>
      ))}
      <Button type="button" variant="outline" className="justify-self-start" onClick={() => setRows((all) => [...all, { key: crypto.randomUUID(), gradeLevelId: '', percent: '100', arrears: true }])}>
        <Plus /> {t('exams.rules.add')}
      </Button>
    </FormDialog>
  )
}
