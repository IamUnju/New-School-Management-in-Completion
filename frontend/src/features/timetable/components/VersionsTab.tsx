import { useEffect, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Play, Send, Square, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { ConfirmDialog } from '@/components/dialogs/ConfirmDialog'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDateTime } from '@/core/utils/format'
import { useAcademicYears, useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { YearSelect } from '@/features/students/components/ClassSelect'
import { useDefaultYearId } from '@/features/students/hooks/useDefaultYearId'
import { timetableApi } from '../api/timetableApi'
import { timetableKeys, useTimetableMutation, useVersions } from '../hooks/useTimetableQueries'
import type { GenerationJob, TimetableVersion } from '../types'

export function VersionsTab() {
  const { t, i18n } = useTranslation()
  const locale = i18n.language === 'en' ? 'en-TZ' : 'sw-TZ'
  const { can } = usePermissions()
  const defaultYear = useDefaultYearId()
  const [chosen, setChosen] = useState<string>()
  const yearId = chosen ?? defaultYear
  const versions = useVersions(yearId)
  const [generating, setGenerating] = useState(false)
  const [jobId, setJobId] = useState<string | null>(null)
  const [publishing, setPublishing] = useState<TimetableVersion | null>(null)
  const publish = useTimetableMutation((id: string) => timetableApi.publish(id), 'timetable.published')
  const remove = useTimetableMutation((id: string) => timetableApi.deleteVersion(id), 'common.deleted')
  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap items-end gap-3">
        <div className="grid w-48 gap-1">
          <label htmlFor="tvYear" className="text-sm font-medium">{t('students.fields.academicYear')}</label>
          <YearSelect id="tvYear" value={yearId} onChange={setChosen} />
        </div>
        {can(Permissions.TIMETABLE_MANAGE) && yearId && !jobId && (
          <Button onClick={() => setGenerating(true)}><Play /> {t('timetable.generate')}</Button>
        )}
      </div>
      {jobId && <JobProgress jobId={jobId} onDone={() => setJobId(null)} />}
      <SimpleTable
        rows={versions.data} loading={versions.isLoading} rowKey={(v) => v.id} empty={t('timetable.noVersions')}
        columns={[
          { key: 'name', header: t('students.fields.name'), cell: (v) => <span className="font-medium">{v.name}</span> },
          {
            key: 'status', header: t('students.fields.status'),
            cell: (v) => <Badge variant={v.status === 'PUBLISHED' ? 'success' : v.status === 'DRAFT' ? 'secondary' : 'outline'}>{t(`timetable.status.${v.status}`)}</Badge>,
          },
          { key: 'lessons', header: t('timetable.lessons'), cell: (v) => v.entries },
          {
            key: 'unassigned', header: t('timetable.unassigned'),
            cell: (v) => <span className={v.unassignedLessons ? 'font-medium text-destructive' : ''}>{v.unassignedLessons}</span>,
          },
          { key: 'date', header: t('timetable.generatedAt'), cell: (v) => formatDateTime(v.generatedAt, locale) },
          {
            key: 'a', header: '', className: 'text-right',
            cell: (v) => v.status === 'DRAFT' && (
              <div className="flex justify-end gap-1">
                {can(Permissions.TIMETABLE_PUBLISH) && (
                  <Button size="sm" variant="outline" onClick={() => setPublishing(v)}><Send /> {t('timetable.publish')}</Button>
                )}
                {can(Permissions.TIMETABLE_MANAGE) && (
                  <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => remove.mutate(v.id)}><Trash2 /></Button>
                )}
              </div>
            ),
          },
        ]}
      />
      {generating && yearId && <GenerateDialog yearId={yearId} onStarted={(id) => { setJobId(id); setGenerating(false) }} onClose={() => setGenerating(false)} />}
      <ConfirmDialog open={Boolean(publishing)} title={t('timetable.publishTitle')}
                     description={publishing ? t('timetable.publishBody', { name: publishing.name }) : undefined}
                     pending={publish.isPending}
                     onConfirm={async () => { if (publishing) await publish.mutateAsync(publishing.id); setPublishing(null) }}
                     onOpenChange={(open) => !open && setPublishing(null)} />
    </div>
  )
}

function GenerateDialog({ yearId, onStarted, onClose }: { yearId: string; onStarted: (jobId: string) => void; onClose: () => void }) {
  const { t } = useTranslation()
  const years = useAcademicYears()
  const terms = years.data?.find((y) => y.id === yearId)?.terms ?? []
  const [termId, setTermId] = useState(terms.find((term) => term.status === 'ACTIVE')?.id ?? '')
  const [name, setName] = useState(t('timetable.defaultName', { date: new Date().toLocaleDateString() }))
  const [seconds, setSeconds] = useState('60')
  const start = useTimetableMutation(() => timetableApi.generate({ academicYearId: yearId, termId: termId || undefined, name: name.trim(),
    timeLimitSeconds: Number(seconds) }), 'timetable.started')
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('timetable.generate')} description={t('timetable.generateHint')}
                pending={start.isPending} submitLabel={t('timetable.start')}
                error={start.isError ? problemMessage(start.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!name.trim()) return; const job = await start.mutateAsync(undefined); onStarted(job.jobId) }}>
      <FormField id="gnName" label={t('students.fields.name')}><Input id="gnName" value={name} onChange={(e) => setName(e.target.value)} /></FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="gnTerm" label={t('timetable.term')}>
          <Select id="gnTerm" value={termId} onChange={(e) => setTermId(e.target.value)}>
            <option value="">{t('timetable.wholeYear')}</option>
            {terms.map((term) => <option key={term.id} value={term.id}>{term.name}</option>)}
          </Select>
        </FormField>
        <FormField id="gnSeconds" label={t('timetable.searchTime')} hint={t('timetable.searchTimeHint')}>
          <Select id="gnSeconds" value={seconds} onChange={(e) => setSeconds(e.target.value)}>
            {['30', '60', '120', '300'].map((s) => <option key={s} value={s}>{t('timetable.seconds', { count: Number(s) })}</option>)}
          </Select>
        </FormField>
      </div>
    </FormDialog>
  )
}

function JobProgress({ jobId, onDone }: { jobId: string; onDone: () => void }) {
  const { t } = useTranslation()
  const school = useSchoolKey()
  const queryClient = useQueryClient()
  const job = useQuery({
    queryKey: ['timetable-job', jobId],
    queryFn: () => timetableApi.job(jobId),
    refetchInterval: (query) => {
      const status = (query.state.data as GenerationJob | undefined)?.status
      return status === 'COMPLETED' || status === 'FAILED' ? false : 1000
    },
  })
  const status = job.data?.status
  useEffect(() => {
    if (status === 'COMPLETED' || status === 'FAILED') {
      void queryClient.invalidateQueries({ queryKey: timetableKeys.all(school) })
    }
  }, [status, queryClient, school])
  const stop = useTimetableMutation(() => timetableApi.stopJob(jobId), 'timetable.stopping')
  const data = job.data
  if (!data) return null
  const finished = data.status === 'COMPLETED' || data.status === 'FAILED'
  return (
    <Card>
      <CardHeader className="flex-row flex-wrap items-center justify-between gap-2">
        <CardTitle>{data.name} · {t(`timetable.jobStatus.${data.status}`)}</CardTitle>
        {finished ? <Button size="sm" variant="outline" onClick={onDone}>{t('timetable.close')}</Button>
          : <Button size="sm" variant="outline" disabled={stop.isPending} onClick={() => stop.mutate(undefined)}><Square /> {t('timetable.stop')}</Button>}
      </CardHeader>
      <CardContent className="grid gap-3">
        <div className="h-2 w-full rounded-full bg-muted" role="progressbar" aria-valuenow={data.progressPercent} aria-valuemin={0} aria-valuemax={100}>
          <div className={`h-2 rounded-full ${data.status === 'FAILED' ? 'bg-destructive' : 'bg-primary'} transition-all`} style={{ width: `${data.progressPercent}%` }} />
        </div>
        <p className="text-sm text-muted-foreground">
          {t('timetable.jobDetail', { lessons: data.lessons, elapsed: data.elapsedSeconds, limit: data.timeLimitSeconds })}
          {data.bestScore && ` · ${t('timetable.score')}: ${data.bestScore}`}
        </p>
        {data.status === 'COMPLETED' && (
          <p className={data.unassignedLessons ? 'text-sm text-destructive' : 'text-sm text-success'}>
            {data.unassignedLessons ? t('timetable.someUnassigned', { count: data.unassignedLessons }) : t('timetable.allPlaced')}
          </p>
        )}
        {data.status === 'FAILED' && <p className="text-sm text-destructive">{data.message}</p>}
        {data.warnings.length > 0 && (
          <details className="text-sm">
            <summary className="cursor-pointer text-amber-700 dark:text-amber-400">{t('timetable.warnings', { count: data.warnings.length })}</summary>
            <ul className="mt-2 list-disc pl-5 text-muted-foreground">{data.warnings.map((w) => <li key={w}>{w}</li>)}</ul>
          </details>
        )}
      </CardContent>
    </Card>
  )
}
