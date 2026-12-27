import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, ArrowUpCircle, Eye } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Label } from '@/components/ui/label'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { PageHeader } from '@/components/forms/PageHeader'
import { ConfirmDialog } from '@/components/dialogs/ConfirmDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { toast } from '@/core/hooks/useToast'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { useAcademicYears, useEducationLevels } from '@/features/school/hooks/useSchoolQueries'
import { studentsApi, type PromotionInput } from '../api/studentsApi'
import { useStudentMutation } from '../hooks/useStudentMutation'
import { YearSelect } from '../components/ClassSelect'
import { useDefaultYearId } from '../hooks/useDefaultYearId'
import { Stat } from '../components/StudentBits'
import { PROMOTION_DECISIONS, type PromotionDecision, type PromotionPreview, type PromotionResult } from '../types'

type Choice = { decision: PromotionDecision; targetClassId?: string }

export default function PromotionPage() {
  const { t } = useTranslation()
  useDocumentTitle(t('students.promotion.title'))
  return (
    <div className="grid gap-6">
      <PageHeader title={t('students.promotion.title')} description={t('students.promotion.intro')} />
      <SchoolRequired><Promotion /></SchoolRequired>
    </div>
  )
}

function Promotion() {
  const { t } = useTranslation()
  const years = useAcademicYears()
  const levels = useEducationLevels()
  const defaultFrom = useDefaultYearId()
  const [fromChoice, setFrom] = useState<string>()
  const [toChoice, setTo] = useState<string>()
  const [gradeLevelId, setGrade] = useState('')
  const [choices, setChoices] = useState<Record<string, Choice>>({})
  const [preview, setPreview] = useState<PromotionPreview | null>(null)
  const [confirming, setConfirming] = useState(false)
  const [result, setResult] = useState<PromotionResult | null>(null)
  const from = fromChoice ?? defaultFrom
  const fromYear = years.data?.find((y) => y.id === from)
  const nextYear = years.data?.filter((y) => fromYear && y.startDate > fromYear.startDate)
    .sort((a, b) => a.startDate.localeCompare(b.startDate))[0]
  const to = toChoice ?? nextYear?.id

  const request = (withChoices: Record<string, Choice>): PromotionInput => ({
    fromAcademicYearId: from!, toAcademicYearId: to!, gradeLevelId: gradeLevelId || undefined,
    decisions: Object.entries(withChoices).map(([studentId, c]) => ({ studentId, ...c })),
  })
  const load = useMutation({
    mutationFn: (withChoices: Record<string, Choice>) => studentsApi.previewPromotion(request(withChoices)),
    onSuccess: (data) => { setPreview(data); setResult(null) },
    onError: (error) => toast.error(problemMessage(error, t('common.failed'))),
  })
  const confirm = useStudentMutation(() => {
    // send every row explicitly so the run does exactly what the preview showed
    const all: Record<string, Choice> = {}
    preview?.rows.filter((r) => !r.problem).forEach((r) => {
      all[r.studentId] = { decision: r.decision, targetClassId: choices[r.studentId]?.targetClassId ?? r.targetClassId }
    })
    return studentsApi.promote(request(all))
  }, 'students.promotion.done')

  const change = (studentId: string, choice: Choice, refresh: boolean) => {
    const next = { ...choices, [studentId]: choice }
    setChoices(next)
    if (refresh) load.mutate(next)
  }
  const grades = levels.data?.flatMap((level) => level.gradeLevels).sort((a, b) => a.sequenceNumber - b.sequenceNumber) ?? []
  const rows = preview?.rows ?? []
  const problems = rows.filter((r) => r.problem).length
  const count = (d: PromotionDecision) => rows.filter((r) => !r.problem && r.decision === d).length

  return (
    <div className="grid gap-4">
      <Card>
        <CardContent className="grid gap-3 pt-6 sm:grid-cols-4 sm:items-end">
          <div className="grid gap-1">
            <Label htmlFor="prFrom">{t('students.promotion.from')}</Label>
            <YearSelect id="prFrom" value={from} onChange={(v) => { setFrom(v); setTo(undefined); setPreview(null); setChoices({}) }} />
          </div>
          <div className="grid gap-1">
            <Label htmlFor="prTo">{t('students.promotion.to')}</Label>
            <YearSelect id="prTo" value={to} onChange={(v) => { setTo(v); setPreview(null); setChoices({}) }} />
          </div>
          <div className="grid gap-1">
            <Label htmlFor="prGrade">{t('students.fields.gradeLevel')}</Label>
            <Select id="prGrade" value={gradeLevelId} onChange={(e) => { setGrade(e.target.value); setPreview(null); setChoices({}) }}>
              <option value="">{t('students.promotion.allGrades')}</option>
              {grades.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
            </Select>
          </div>
          <Button disabled={!from || !to || load.isPending} onClick={() => load.mutate(choices)}>
            <Eye /> {load.isPending ? t('common.pleaseWait') : t('students.promotion.preview')}
          </Button>
        </CardContent>
      </Card>

      {result && (
        <Card>
          <CardHeader><CardTitle>{t('students.promotion.resultTitle')}</CardTitle></CardHeader>
          <CardContent className="grid gap-3">
            <div className="grid grid-cols-2 gap-2 sm:grid-cols-5">
              <Stat label={t('students.decision.PROMOTE')} value={result.promoted} tone="good" />
              <Stat label={t('students.decision.REPEAT')} value={result.repeated} tone="warn" />
              <Stat label={t('students.decision.GRADUATE')} value={result.graduated} />
              <Stat label={t('students.decision.WITHDRAW')} value={result.withdrawn} />
              <Stat label={t('students.promotion.skipped')} value={result.skipped} tone={result.skipped ? 'bad' : undefined} />
            </div>
            {result.skippedStudents.map((s) => (
              <p key={s.studentId} className="text-sm text-destructive">{s.fullName}: {t(`students.promotion.problem.${s.reason}`)}</p>
            ))}
          </CardContent>
        </Card>
      )}

      {preview && !result && (
        <>
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-5">
            <Stat label={t('students.decision.PROMOTE')} value={count('PROMOTE')} tone="good" />
            <Stat label={t('students.decision.REPEAT')} value={count('REPEAT')} tone="warn" />
            <Stat label={t('students.decision.GRADUATE')} value={count('GRADUATE')} />
            <Stat label={t('students.decision.WITHDRAW')} value={count('WITHDRAW')} />
            <Stat label={t('students.promotion.problems')} value={problems} tone={problems ? 'bad' : undefined} />
          </div>
          {problems > 0 && (
            <p className="flex items-center gap-2 text-sm text-amber-700 dark:text-amber-400">
              <AlertTriangle className="size-4" /> {t('students.promotion.problemsHint')}
            </p>
          )}
          <SimpleTable
            rows={rows} rowKey={(r) => r.studentId} empty={t('students.promotion.empty')}
            columns={[
              {
                key: 'student', header: t('students.fields.name'),
                cell: (r) => <span><span className="block font-medium">{r.fullName}</span><span className="text-xs text-muted-foreground">{r.admissionNumber}</span></span>,
              },
              { key: 'current', header: preview.fromAcademicYearName, cell: (r) => r.currentClassName },
              {
                key: 'decision', header: t('students.promotion.decision'),
                cell: (r) => (
                  <Select aria-label={t('students.promotion.decision')} value={r.decision} className="min-w-36"
                          onChange={(e) => change(r.studentId, { decision: e.target.value as PromotionDecision }, true)}>
                    {PROMOTION_DECISIONS.filter((d) => !(r.finalGrade && d === 'PROMOTE')).map((d) => (
                      <option key={d} value={d}>{t(`students.decision.${d}`)}</option>
                    ))}
                  </Select>
                ),
              },
              {
                key: 'target', header: preview.toAcademicYearName,
                cell: (r) => {
                  if (r.problem) return <Badge variant="destructive">{t(`students.promotion.problem.${r.problem}`)}</Badge>
                  if (!r.targetClassId) return <span className="text-muted-foreground">—</span>
                  const grade = preview.targetClasses.find((c) => c.classId === r.targetClassId)?.gradeLevelId
                  const options = preview.targetClasses.filter((c) => c.gradeLevelId === grade)
                  return (
                    <Select aria-label={t('students.promotion.targetClass')} className="min-w-36"
                            value={choices[r.studentId]?.targetClassId ?? r.targetClassId}
                            onChange={(e) => change(r.studentId, { decision: r.decision, targetClassId: e.target.value }, false)}>
                      {options.map((c) => <option key={c.classId} value={c.classId}>{c.name}</option>)}
                    </Select>
                  )
                },
              },
            ]}
          />
          <div className="flex justify-end">
            <Button size="lg" disabled={rows.length === problems || confirm.isPending} onClick={() => setConfirming(true)}>
              <ArrowUpCircle /> {t('students.promotion.confirm', { count: rows.length - problems })}
            </Button>
          </div>
        </>
      )}
      <ConfirmDialog open={confirming} title={t('students.promotion.confirmTitle')}
                     description={t('students.promotion.confirmBody', { from: preview?.fromAcademicYearName, to: preview?.toAcademicYearName })}
                     pending={confirm.isPending}
                     onConfirm={async () => {
                       const outcome = await confirm.mutateAsync(undefined)
                       setResult(outcome)
                       setChoices({})
                       setConfirming(false)
                     }}
                     onOpenChange={setConfirming} />
    </div>
  )
}
