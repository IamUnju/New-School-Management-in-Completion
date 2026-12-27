import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Building2 } from 'lucide-react'
import { Select } from '@/components/ui/select'
import { useAuthStore } from '@/core/auth/authStore'
import { usePlatformSchools } from '@/features/school/hooks/useSchoolQueries'

/** Super Administrator only: choose the school to act in (sent as X-School-Id). */
export function SchoolSwitcher() {
  const { t } = useTranslation()
  const queryClient = useQueryClient()
  const { selectedSchoolId, selectSchool } = useAuthStore()
  const schools = usePlatformSchools('', 0)
  return (
    <label className="flex items-center gap-2">
      <Building2 className="size-4 text-muted-foreground" />
      <span className="sr-only">{t('platform.currentSchool')}</span>
      <Select
        className="h-9 w-44 sm:w-56"
        value={selectedSchoolId ?? ''}
        onChange={(event) => {
          selectSchool(event.target.value || null)
          queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== 'platform' })
        }}
      >
        <option value="">{t('platform.noSchool')}</option>
        {schools.data?.content.map((school) => (
          <option key={school.id} value={school.id}>{school.name}</option>
        ))}
      </Select>
    </label>
  )
}
