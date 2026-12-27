import type { Assessment } from '@/features/examinations/types'

/** Marks still to be entered or submitted: examination papers, and published assessments whose date has come. */
export function marksPending(list: Assessment[], today: string) {
  return list.filter((a) => !a.marksSubmitted && a.status !== 'DRAFT'
    && (Boolean(a.examinationId) || (a.dueDate ?? a.assessmentDate ?? today) <= today))
}

/** Assignments with work handed in online and marks not yet submitted. */
export function toMark(list: Assessment[]) {
  return list.filter((a) => a.acceptsSubmissions && a.submissions > 0 && !a.marksSubmitted)
}
