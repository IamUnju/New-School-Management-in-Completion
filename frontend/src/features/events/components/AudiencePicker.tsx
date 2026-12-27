import { useTranslation } from 'react-i18next'
import { Plus, X } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Select } from '@/components/ui/select'
import { useAcademicYears, useClasses, useEducationLevels } from '@/features/school/hooks/useSchoolQueries'
import type { Audience, AudienceType } from '../types'

const TYPES: AudienceType[] = ['ALL', 'PARENTS', 'STAFF', 'STUDENTS', 'CLASS', 'GRADE_LEVEL']

/** Same audience shape for events, announcements and bulk SMS: whole groups, one class or one grade level. */
export function AudiencePicker({ value, onChange }: { value: Audience[]; onChange: (value: Audience[]) => void }) {
  const { t } = useTranslation()
  const years = useAcademicYears()
  const yearId = years.data?.find((y) => y.current)?.id ?? years.data?.[0]?.id
  const classes = useClasses(yearId)
  const levels = useEducationLevels()
  const grades = levels.data?.flatMap((l) => l.gradeLevels) ?? []
  const labelOf = (a: Audience) => {
    if (a.type === 'CLASS') return classes.data?.find((c) => c.id === a.classId)?.name ?? a.label ?? t('events.audience.CLASS')
    if (a.type === 'GRADE_LEVEL') return grades.find((g) => g.id === a.gradeLevelId)?.name ?? a.label ?? t('events.audience.GRADE_LEVEL')
    return t(`events.audience.${a.type}`)
  }
  const key = (a: Audience) => `${a.type}:${a.classId ?? ''}:${a.gradeLevelId ?? ''}`
  const add = (a: Audience) => {
    if (value.some((x) => key(x) === key(a))) return
    onChange(a.type === 'ALL' ? [a] : [...value.filter((x) => x.type !== 'ALL'), a])
  }
  return (
    <div className="grid gap-2">
      <div className="flex min-h-8 flex-wrap gap-1">
        {value.length === 0 && <span className="text-sm text-muted-foreground">{t('events.audience.none')}</span>}
        {value.map((a) => (
          <Badge key={key(a)} variant="secondary" className="gap-1">
            {labelOf(a)}
            <button type="button" aria-label={t('common.remove')} onClick={() => onChange(value.filter((x) => key(x) !== key(a)))}><X className="size-3" /></button>
          </Badge>
        ))}
      </div>
      <div className="flex flex-wrap gap-2">
        {TYPES.filter((x) => x !== 'CLASS' && x !== 'GRADE_LEVEL').map((type) => (
          <Button key={type} type="button" size="sm" variant="outline" onClick={() => add({ type })}><Plus /> {t(`events.audience.${type}`)}</Button>
        ))}
        <Select aria-label={t('events.audience.CLASS')} className="w-40" value="" onChange={(e) => e.target.value && add({ type: 'CLASS', classId: e.target.value })}>
          <option value="">{t('events.audience.CLASS')}…</option>
          {classes.data?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </Select>
        <Select aria-label={t('events.audience.GRADE_LEVEL')} className="w-40" value="" onChange={(e) => e.target.value && add({ type: 'GRADE_LEVEL', gradeLevelId: e.target.value })}>
          <option value="">{t('events.audience.GRADE_LEVEL')}…</option>
          {grades.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
        </Select>
      </div>
    </div>
  )
}

export function AudienceBadges({ audiences }: { audiences: Audience[] }) {
  const { t } = useTranslation()
  return (
    <span className="flex flex-wrap gap-1">
      {audiences.map((a, i) => <Badge key={i} variant="outline">{a.label ?? t(`events.audience.${a.type}`)}</Badge>)}
    </span>
  )
}
