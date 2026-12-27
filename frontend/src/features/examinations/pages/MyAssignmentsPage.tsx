import { useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Download, Upload } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { PageHeader } from '@/components/forms/PageHeader'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { toast } from '@/core/hooks/useToast'
import { formatDate, formatDateTime } from '@/core/utils/format'
import { myAssignmentsApi, saveBlob } from '../api/resultsApi'
import { useMyAssignments, useResultsMutation } from '../hooks/useResultsQueries'
import type { StudentAssignment } from '../types'

/** The signed-in student's assignments this term: read, download, turn in work, see the mark. */
export default function MyAssignmentsPage() {
  const { t } = useTranslation()
  useDocumentTitle(t('nav.myAssignments'))
  const list = useMyAssignments()
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.myAssignments')} description={t('assignments.intro')} />
      {list.isError && <p className="rounded-xl border bg-card p-6 text-center text-sm text-muted-foreground">{problemMessage(list.error, t('common.failed'))}</p>}
      {list.data?.length === 0 && <p className="rounded-xl border bg-card p-6 text-center text-sm text-muted-foreground">{t('assignments.none')}</p>}
      <div className="grid gap-3 lg:grid-cols-2">
        {list.data?.map((a) => <AssignmentCard key={a.assessmentId} assignment={a} />)}
      </div>
    </div>
  )
}

function AssignmentCard({ assignment: a }: { assignment: StudentAssignment }) {
  const { t } = useTranslation()
  const input = useRef<HTMLInputElement>(null)
  const [busy, setBusy] = useState(false)
  const turnIn = useResultsMutation((file: File) => myAssignmentsApi.turnIn(a.assessmentId, file), 'assignments.turnedIn')
  const get = async (kind: 'attachment' | 'submission') => {
    setBusy(true)
    try {
      const data = kind === 'attachment' ? await myAssignmentsApi.attachment(a.assessmentId) : await myAssignmentsApi.submission(a.assessmentId)
      saveBlob(data, (kind === 'attachment' ? a.attachmentName : a.submissionName) ?? 'file')
    } catch (error) {
      toast.error(problemMessage(error, t('common.failed')))
    } finally {
      setBusy(false)
    }
  }
  const marked = a.markStatus !== undefined && a.markStatus !== null
  return (
    <article className="grid gap-2 rounded-xl border bg-card p-4">
      <div className="flex items-start justify-between gap-2">
        <div>
          <h3 className="font-semibold">{a.title}</h3>
          <p className="text-xs text-muted-foreground">{a.subjectName} · {a.typeName} · {t('marks.outOf', { max: Number(a.maximumMarks) })}</p>
        </div>
        {marked ? <Badge variant="success">{a.marks !== undefined && a.marks !== null ? `${Number(a.marks)}/${Number(a.maximumMarks)}` : (a.competencyGrade ?? t(`marks.kind.${a.markStatus}`))}</Badge>
          : a.open ? <Badge variant="secondary">{t('assignments.open')}</Badge> : <Badge variant="outline">{t('assignments.closed')}</Badge>}
      </div>
      {a.dueDate && <p className="text-sm">{t('marks.due', { date: formatDate(a.dueDate) })}</p>}
      {a.instructions && <p className="whitespace-pre-line text-sm text-muted-foreground">{a.instructions}</p>}
      {a.teacherComment && <p className="rounded-md bg-muted px-3 py-2 text-sm">{a.teacherComment}</p>}
      <div className="flex flex-wrap gap-2">
        {a.attachmentName && <Button size="sm" variant="outline" disabled={busy} onClick={() => get('attachment')}><Download /> {a.attachmentName}</Button>}
        {a.submissionName && <Button size="sm" variant="ghost" disabled={busy} onClick={() => get('submission')}><Download /> {t('assignments.mine', { name: a.submissionName })}</Button>}
        {a.open && (
          <Button size="sm" disabled={turnIn.isPending} onClick={() => input.current?.click()}>
            <Upload /> {a.submissionName ? t('assignments.replace') : t('assignments.turnIn')}
          </Button>
        )}
      </div>
      {a.turnedInAt && <p className="text-xs text-muted-foreground">{t('assignments.turnedInAt', { date: formatDateTime(a.turnedInAt) })}</p>}
      <input ref={input} type="file" className="hidden" accept=".pdf,.jpg,.jpeg,.png,.doc,.docx,.xlsx,.pptx,.txt"
             onChange={(e) => { const file = e.target.files?.[0]; if (file) turnIn.mutate(file); e.target.value = '' }} />
    </article>
  )
}
