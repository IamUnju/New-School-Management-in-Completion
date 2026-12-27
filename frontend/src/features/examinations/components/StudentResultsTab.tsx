import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { SimpleTable } from '@/components/ui/simple-table'
import { formatDate } from '@/core/utils/format'
import { useStudentReportCards } from '../hooks/useResultsQueries'
import { ReportCardDialog } from './ExamResultsTab'

const num = (value: unknown) => (value === undefined || value === null || value === '' ? '—' : String(Number(value)))

/** A student's published results over terms and years (newest first). */
export function StudentResultsTab({ studentId }: { studentId: string }) {
  const { t } = useTranslation()
  const cards = useStudentReportCards(studentId)
  const [open, setOpen] = useState<string>()
  return (
    <section className="grid gap-3">
      <SimpleTable rows={cards.data} loading={cards.isLoading} rowKey={(c) => c.id} empty={t('results.noPublished')}
        columns={[
          { key: 'e', header: t('nav.examinations'), cell: (c) => (
            <button type="button" className="text-left font-medium text-primary hover:underline" onClick={() => setOpen(c.id)}>
              {c.examinationName}<span className="block text-xs font-normal text-muted-foreground">{c.termName} · {c.className}</span>
            </button>
          ) },
          { key: 'a', header: t('results.average'), className: 'text-right', cell: (c) => num(c.average) },
          { key: 'g', header: t('results.grade'), className: 'text-center', cell: (c) => <span className="font-semibold">{c.grade ?? '—'}</span> },
          { key: 'd', header: t('results.division'), className: 'text-center', cell: (c) => c.division ?? '—' },
          { key: 'p', header: t('results.classPosition'), className: 'text-center', cell: (c) => (c.classPosition ? `${c.classPosition}/${c.classSize}` : '—') },
          { key: 't', header: t('results.publishedOn'), cell: (c) => formatDate(c.publishedAt) },
        ]} />
      {open && <ReportCardDialog id={open} onClose={() => setOpen(undefined)} />}
    </section>
  )
}
