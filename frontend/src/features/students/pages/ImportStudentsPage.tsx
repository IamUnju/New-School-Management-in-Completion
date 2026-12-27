import { useState } from 'react'
import { Link } from 'react-router'
import { useMutation } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { CheckCircle2, Download, FileCheck2, Upload } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { SimpleTable } from '@/components/ui/simple-table'
import { PageHeader } from '@/components/forms/PageHeader'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { toast } from '@/core/hooks/useToast'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { saveBlob, studentsApi } from '../api/studentsApi'
import { useStudentMutation } from '../hooks/useStudentMutation'
import { YearSelect } from '../components/ClassSelect'
import { useDefaultYearId } from '../hooks/useDefaultYearId'
import { Stat } from '../components/StudentBits'
import type { ImportReport } from '../types'

export default function ImportStudentsPage() {
  const { t } = useTranslation()
  useDocumentTitle(t('students.import.title'))
  return (
    <div className="grid gap-6">
      <PageHeader title={t('students.import.title')} description={t('students.import.intro')} />
      <SchoolRequired><Importer /></SchoolRequired>
    </div>
  )
}

function Importer() {
  const { t } = useTranslation()
  const defaultYear = useDefaultYearId()
  const [chosenYear, setYear] = useState<string>()
  const [file, setFile] = useState<File | null>(null)
  const [report, setReport] = useState<ImportReport | null>(null)
  const yearId = chosenYear ?? defaultYear
  const validate = useMutation({
    mutationFn: () => studentsApi.importFile(file!, false, yearId),
    onSuccess: setReport,
    onError: (error) => toast.error(problemMessage(error, t('common.failed'))),
  })
  const commit = useStudentMutation(() => studentsApi.importFile(file!, true, yearId), 'students.import.done')
  const valid = report && report.errors.length === 0 && report.totalRows > 0

  return (
    <div className="grid gap-4">
      <Card>
        <CardHeader>
          <CardTitle>{t('students.import.step1')}</CardTitle>
          <CardDescription>{t('students.import.templateHint')}</CardDescription>
        </CardHeader>
        <CardContent>
          <Button variant="outline" onClick={async () => {
            try {
              saveBlob(await studentsApi.importTemplate(), 'students-import-template.csv')
            } catch (error) {
              toast.error(problemMessage(error, t('common.failed')))
            }
          }}><Download /> {t('students.import.template')}</Button>
        </CardContent>
      </Card>
      <Card>
        <CardHeader>
          <CardTitle>{t('students.import.step2')}</CardTitle>
          <CardDescription>{t('students.import.fileHint')}</CardDescription>
        </CardHeader>
        <CardContent className="grid gap-3 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
          <div className="grid gap-1">
            <Label htmlFor="imYear">{t('students.fields.academicYear')}</Label>
            <YearSelect id="imYear" value={yearId} onChange={(v) => { setYear(v); setReport(null) }} />
          </div>
          <div className="grid gap-1">
            <Label htmlFor="imFile">{t('students.import.file')}</Label>
            <Input id="imFile" type="file" accept=".xlsx,.xls,.csv"
                   onChange={(e) => { setFile(e.target.files?.[0] ?? null); setReport(null) }} />
          </div>
          <Button disabled={!file || validate.isPending} onClick={() => validate.mutate()}>
            <FileCheck2 /> {validate.isPending ? t('common.pleaseWait') : t('students.import.validate')}
          </Button>
        </CardContent>
      </Card>

      {report && (
        <Card>
          <CardHeader>
            <CardTitle>{report.committed ? t('students.import.imported') : t('students.import.report')}</CardTitle>
          </CardHeader>
          <CardContent className="grid gap-4">
            <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
              <Stat label={t('students.import.rows')} value={report.totalRows} />
              <Stat label={t('students.import.validRows')} value={report.validRows} tone="good" />
              <Stat label={t('students.import.errors')} value={report.errors.length} tone={report.errors.length ? 'bad' : undefined} />
              {report.committed && <Stat label={t('students.import.created')} value={report.studentsCreated} tone="good" />}
            </div>
            {report.committed ? (
              <div className="grid gap-2">
                <p className="flex items-center gap-2 text-success"><CheckCircle2 className="size-5" />
                  {t('students.import.summary', { students: report.studentsCreated, created: report.guardiansCreated, reused: report.guardiansReused })}
                </p>
                <Button asChild variant="outline" className="justify-self-start"><Link to="/admin/students">{t('nav.students')}</Link></Button>
              </div>
            ) : report.errors.length > 0 ? (
              <SimpleTable
                rows={report.errors} rowKey={(e) => `${e.row}-${e.column}-${e.message}`} empty=""
                columns={[
                  { key: 'row', header: t('students.import.row'), cell: (e) => e.row },
                  { key: 'column', header: t('students.import.column'), cell: (e) => <code className="text-xs">{e.column ?? '—'}</code> },
                  { key: 'message', header: t('students.import.problem'), cell: (e) => e.message },
                ]}
              />
            ) : null}
            {valid && !report.committed && (
              <div className="flex flex-wrap items-center gap-3">
                <p className="text-sm text-muted-foreground">{t('students.import.readyHint', { count: report.validRows })}</p>
                <Button disabled={commit.isPending} onClick={async () => setReport(await commit.mutateAsync(undefined))}>
                  <Upload /> {commit.isPending ? t('common.pleaseWait') : t('students.import.commit', { count: report.validRows })}
                </Button>
              </div>
            )}
            {commit.isError && <p role="alert" className="text-sm text-destructive">{problemMessage(commit.error, t('common.failed'))}</p>}
          </CardContent>
        </Card>
      )}
    </div>
  )
}
