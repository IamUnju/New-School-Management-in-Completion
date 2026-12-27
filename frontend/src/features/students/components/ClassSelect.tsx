import { useTranslation } from 'react-i18next'
import { Select } from '@/components/ui/select'
import { useAcademicYears, useClasses } from '@/features/school/hooks/useSchoolQueries'

export function YearSelect({ id, value, onChange, allowEmpty }: {
  id: string; value?: string; onChange: (value: string) => void; allowEmpty?: boolean
}) {
  const { t } = useTranslation()
  const years = useAcademicYears()
  return (
    <Select id={id} value={value ?? ''} onChange={(e) => onChange(e.target.value)}>
      {allowEmpty && <option value="">{t('students.allYears')}</option>}
      {!allowEmpty && !value && <option value="">{t('common.choose')}</option>}
      {years.data?.map((year) => (
        <option key={year.id} value={year.id}>{year.name}{year.current ? ` · ${t('students.currentYear')}` : ''}</option>
      ))}
    </Select>
  )
}

export function ClassSelect({ id, yearId, value, onChange, placeholder, activeOnly = true, invalid }: {
  id: string; yearId?: string; value?: string; onChange: (value: string) => void; placeholder?: string
  activeOnly?: boolean; invalid?: boolean
}) {
  const { t } = useTranslation()
  const classes = useClasses(yearId)
  return (
    <Select id={id} value={value ?? ''} aria-invalid={invalid || undefined} onChange={(e) => onChange(e.target.value)}
            disabled={!yearId}>
      <option value="">{placeholder ?? t('common.choose')}</option>
      {classes.data?.filter((c) => !activeOnly || c.status === 'ACTIVE').map((c) => (
        <option key={c.id} value={c.id}>{c.name}</option>
      ))}
    </Select>
  )
}
