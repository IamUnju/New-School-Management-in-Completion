import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ChevronDown, FileDown } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { problemMessage } from '@/core/api/axiosClient'
import { toast } from '@/core/hooks/useToast'
import { cn } from '@/core/utils/cn'
import { formatDate } from '@/core/utils/format'
import { saveBlob } from '@/features/examinations/api/resultsApi'
import type { ReportCard } from '@/features/examinations/types'
import { portalApi } from '../api/portalApi'

/** A published report card: headline figures, subject table (opens on tap) and the PDF. */
export function ReportCardDetails({ studentId, card, defaultOpen }: { studentId: string; card: ReportCard; defaultOpen?: boolean }) {
  const { t, i18n } = useTranslation()
  const [open, setOpen] = useState(Boolean(defaultOpen))
  const [busy, setBusy] = useState(false)
  const percentage = card.gradingType === 'PERCENTAGE'
  const download = async () => {
    setBusy(true)
    try {
      saveBlob(await portalApi.reportCardPdf(studentId, card.id), `report-card-${card.examinationName}.pdf`)
    } catch (error) {
      toast.error(problemMessage(error, t('common.failed')))
    } finally {
      setBusy(false)
    }
  }
  const comments = card.comments.filter((c) => c.type !== 'SUBJECT_TEACHER')
  return (
    <article className="grid gap-3 rounded-xl border bg-card p-4">
      <button type="button" className="flex items-start justify-between gap-3 text-left" onClick={() => setOpen((v) => !v)} aria-expanded={open}>
        <div className="min-w-0">
          <h3 className="font-semibold">{card.examinationName}</h3>
          <p className="text-xs text-muted-foreground">{card.termName} · {card.className} · {formatDate(card.publishedAt, i18n.language)}</p>
        </div>
        <ChevronDown className={cn('mt-1 size-4 shrink-0 transition-transform', open && 'rotate-180')} />
      </button>
      <div className="grid grid-cols-3 gap-2 text-center">
        {percentage ? (
          <>
            <Figure label={t('portal.results.average')} value={card.average != null ? `${Number(card.average).toFixed(1)}%` : '—'} />
            <Figure label={card.division ? t('portal.results.division') : t('portal.results.grade')} value={card.division ?? card.grade ?? '—'} />
            <Figure label={t('portal.results.position')} value={card.classPosition ? `${card.classPosition}/${card.classSize ?? '?'}` : '—'} />
          </>
        ) : (
          <>
            <Figure label={t('portal.results.grade')} value={card.grade ?? '—'} />
            <Figure label={t('portal.results.present')} value={String(card.daysPresent)} />
            <Figure label={t('portal.results.absent')} value={String(card.daysAbsent)} />
          </>
        )}
      </div>
      {open && (
        <>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="text-xs text-muted-foreground">
                <tr>
                  <th className="py-1 text-left font-medium">{t('portal.results.subject')}</th>
                  {percentage && <th className="py-1 text-right font-medium">%</th>}
                  <th className="py-1 text-right font-medium">{t('portal.results.grade')}</th>
                  {percentage && <th className="py-1 text-right font-medium">{t('portal.results.pos')}</th>}
                </tr>
              </thead>
              <tbody>
                {card.subjectLines.map((line) => (
                  <tr key={line.subjectId} className="border-t">
                    <td className="py-1.5">
                      {line.subjectName ?? line.subjectCode}
                      {line.teacherComment && <span className="block text-xs text-muted-foreground">{line.teacherComment}</span>}
                    </td>
                    {percentage && <td className="py-1.5 text-right tabular-nums">{line.percentage != null ? Number(line.percentage).toFixed(1) : '—'}</td>}
                    <td className="py-1.5 text-right"><Badge variant="outline">{line.grade ?? '—'}</Badge></td>
                    {percentage && <td className="py-1.5 text-right tabular-nums">{line.position ?? '—'}</td>}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {comments.map((c) => (
            <p key={c.type} className="rounded-lg bg-muted/50 p-2 text-sm">
              <span className="block text-xs font-medium text-muted-foreground">{t(`results.comment.${c.type}`)}</span>
              {c.text}
            </p>
          ))}
        </>
      )}
      <Button variant="outline" size="sm" className="justify-self-start" disabled={busy} onClick={download}>
        <FileDown /> {t('portal.results.downloadPdf')}
      </Button>
    </article>
  )
}

function Figure({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-lg bg-muted/50 px-2 py-2">
      <p className="text-lg font-bold tabular-nums leading-tight">{value}</p>
      <p className="text-[11px] uppercase tracking-wide text-muted-foreground">{label}</p>
    </div>
  )
}
