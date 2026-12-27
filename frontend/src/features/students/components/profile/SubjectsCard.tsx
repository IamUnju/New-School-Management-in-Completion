import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Save } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Select } from '@/components/ui/select'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { academicsApi } from '@/features/academics/api/academicsApi'
import { useAcademicsMutation, useCombinations, useStudentSubjects } from '@/features/academics/hooks/useAcademicsQueries'
import type { StudentSubjects } from '@/features/academics/types'

/** The student's subjects this year: compulsory ones, O-Level electives and the A-Level combination. */
export function SubjectsCard({ enrollmentId }: { enrollmentId: string }) {
  const subjects = useStudentSubjects(enrollmentId)
  if (!subjects.data) return null
  return <SubjectsEditor key={subjects.dataUpdatedAt} data={subjects.data} />
}

function SubjectsEditor({ data }: { data: StudentSubjects }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.STUDENT_MANAGE, Permissions.ACADEMICS_MANAGE)
  const combinations = useCombinations()
  const aLevel = data.levelCode === 'A_LEVEL'
  const [combinationId, setCombinationId] = useState(data.combinationId ?? '')
  const [electives, setElectives] = useState<Set<string>>(
    () => new Set(data.subjects.filter((s) => !s.compulsory && s.selected).map((s) => s.classSubjectId)))
  const saveCombination = useAcademicsMutation(() => academicsApi.setCombination(data.enrollmentId, combinationId || null))
  const saveElectives = useAcademicsMutation(() => academicsApi.setElectives(data.enrollmentId, [...electives]))
  const compulsory = data.subjects.filter((s) => s.compulsory)
  const optional = data.subjects.filter((s) => !s.compulsory)
  return (
    <Card>
      <CardHeader><CardTitle>{t('students.subjects.title', { className: data.className })}</CardTitle></CardHeader>
      <CardContent className="grid gap-4">
        {aLevel && (
          <div className="flex flex-wrap items-end gap-2">
            <div className="grid min-w-56 gap-1">
              <label htmlFor="sbCombination" className="text-sm font-medium">{t('students.subjects.combination')}</label>
              <Select id="sbCombination" value={combinationId} disabled={!manage} onChange={(e) => setCombinationId(e.target.value)}>
                <option value="">—</option>
                {combinations.data?.map((c) => <option key={c.id} value={c.id}>{c.code}{c.name ? ` · ${c.name}` : ''}</option>)}
              </Select>
            </div>
            {manage && combinationId !== (data.combinationId ?? '') && (
              <Button disabled={saveCombination.isPending} onClick={() => saveCombination.mutate(undefined)}><Save /> {t('common.save')}</Button>
            )}
          </div>
        )}
        <div className="grid gap-2">
          <p className="text-sm font-medium">{t('students.subjects.compulsory')}</p>
          <div className="flex flex-wrap gap-1">
            {compulsory.length === 0 && <span className="text-sm text-muted-foreground">{t('students.subjects.none')}</span>}
            {compulsory.map((s) => <Badge key={s.classSubjectId} variant="secondary">{s.subjectName}</Badge>)}
          </div>
        </div>
        {optional.length > 0 && (
          <div className="grid gap-2">
            <p className="text-sm font-medium">{aLevel ? t('students.subjects.fromCombination') : t('students.subjects.electives')}</p>
            <div className="flex flex-wrap gap-3">
              {optional.map((s) => (
                <label key={s.classSubjectId} className="flex items-center gap-2 text-sm">
                  <input type="checkbox" className="size-4 accent-primary" disabled={!manage || aLevel}
                         checked={aLevel ? s.selected : electives.has(s.classSubjectId)}
                         onChange={(e) => setElectives((current) => {
                           const next = new Set(current)
                           if (e.target.checked) next.add(s.classSubjectId)
                           else next.delete(s.classSubjectId)
                           return next
                         })} />
                  {s.subjectName}
                </label>
              ))}
            </div>
            {manage && !aLevel && (
              <Button className="justify-self-start" variant="outline" disabled={saveElectives.isPending} onClick={() => saveElectives.mutate(undefined)}>
                <Save /> {t('students.subjects.saveElectives')}
              </Button>
            )}
          </div>
        )}
      </CardContent>
    </Card>
  )
}
