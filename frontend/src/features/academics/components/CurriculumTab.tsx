import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Label } from '@/components/ui/label'
import { Select } from '@/components/ui/select'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { useEducationLevels } from '@/features/school/hooks/useSchoolQueries'
import { academicsApi } from '../api/academicsApi'
import { useAcademicsMutation, useCurriculums, useSubjects } from '../hooks/useAcademicsQueries'

type Mark = 'none' | 'compulsory' | 'elective'

/** Subjects per grade level: tap a subject to cycle not taught → compulsory → elective. */
export function CurriculumTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.ACADEMICS_MANAGE)
  const curriculums = useCurriculums()
  const subjects = useSubjects()
  const levels = useEducationLevels()
  const [chosenCurriculum, setCurriculum] = useState<string>()
  const [chosenGrade, setGrade] = useState<string>()
  const curriculum = curriculums.data?.find((c) => c.id === chosenCurriculum) ?? curriculums.data?.[0]
  const grades = (levels.data ?? []).filter((l) => curriculum?.levelIds.includes(l.id)).flatMap((l) => l.gradeLevels.map((g) => ({ ...g, levelId: l.id })))
  const grade = grades.find((g) => g.id === chosenGrade) ?? grades[0]
  const put = useAcademicsMutation((v: { subjectId: string; compulsory: boolean }) =>
    academicsApi.putCurriculumSubject(curriculum!.id, { gradeLevelId: grade!.id, ...v }))
  const remove = useAcademicsMutation((subjectId: string) => academicsApi.removeCurriculumSubject(curriculum!.id, grade!.id, subjectId))

  if (!curriculum) return <p className="text-muted-foreground">{t('academics.curriculum.empty')}</p>
  const markOf = (subjectId: string): Mark => {
    const entry = curriculum.subjects.find((s) => s.gradeLevelId === grade?.id && s.subjectId === subjectId)
    return !entry ? 'none' : entry.compulsory ? 'compulsory' : 'elective'
  }
  const cycle = (subjectId: string) => {
    const mark = markOf(subjectId)
    if (mark === 'none') put.mutate({ subjectId, compulsory: true })
    else if (mark === 'compulsory') put.mutate({ subjectId, compulsory: false })
    else remove.mutate(subjectId)
  }
  const style: Record<Mark, string> = {
    none: 'border-dashed text-muted-foreground',
    compulsory: 'border-primary bg-primary text-primary-foreground',
    elective: 'border-primary bg-primary/10 text-primary',
  }
  return (
    <div className="grid gap-4">
      <div className="flex flex-wrap items-end gap-3">
        <div className="grid gap-1">
          <Label htmlFor="cuCurr">{t('academics.curriculum.title')}</Label>
          <Select id="cuCurr" value={curriculum.id} onChange={(e) => setCurriculum(e.target.value)}>
            {curriculums.data?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </Select>
        </div>
        <div className="grid gap-1">
          <Label htmlFor="cuGrade">{t('students.fields.gradeLevel')}</Label>
          <Select id="cuGrade" value={grade?.id ?? ''} onChange={(e) => setGrade(e.target.value)}>
            {grades.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
          </Select>
        </div>
      </div>
      <p className="text-sm text-muted-foreground">{manage ? t('academics.curriculum.hint') : t('academics.curriculum.legend')}</p>
      <div className="flex flex-wrap gap-2">
        {subjects.data?.filter((s) => s.active).map((s) => {
          const mark = markOf(s.id)
          return (
            <button key={s.id} type="button" disabled={!manage || put.isPending || remove.isPending} onClick={() => cycle(s.id)}
                    className={`rounded-full border px-3 py-1.5 text-sm transition-colors ${style[mark]}`}
                    aria-pressed={mark !== 'none'} title={t(`academics.curriculum.${mark}`)}>
              {s.name}{mark === 'elective' ? ` · ${t('academics.curriculum.elective')}` : ''}
            </button>
          )
        })}
      </div>
    </div>
  )
}
