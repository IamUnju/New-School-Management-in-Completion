import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router'
import { Tabs } from '@/components/ui/tabs'
import { PageHeader } from '@/components/forms/PageHeader'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { SchoolRequired } from '../components/SchoolRequired'
import { SchoolProfileTab } from '../components/SchoolProfileTab'
import { AcademicCalendarTab } from '../components/AcademicCalendarTab'
import { GradeLevelsTab } from '../components/GradeLevelsTab'
import { StreamsTab } from '../components/StreamsTab'
import { ClassesTab } from '../components/ClassesTab'
import { ClassroomsTab } from '../components/ClassroomsTab'
import { SettingsTab } from '../components/SettingsTab'

const TABS = ['profile', 'calendar', 'levels', 'streams', 'classes', 'rooms', 'settings'] as const
type Tab = (typeof TABS)[number]

/** School profile and academic structure, one tab per area. The tab is kept in the URL (?tab=). */
export default function SchoolSetupPage() {
  const { t } = useTranslation()
  const [params, setParams] = useSearchParams()
  const requested = params.get('tab') as Tab | null
  const tab: Tab = requested && TABS.includes(requested) ? requested : 'profile'
  useDocumentTitle(t('nav.school'))

  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.school')} description={t('school.intro')} />
      <SchoolRequired>
        <Tabs
          items={TABS.map((value) => ({ value, label: t(`school.tabs.${value}`) }))}
          value={tab}
          onChange={(value) => setParams({ tab: value }, { replace: true })}
        />
        {tab === 'profile' && <SchoolProfileTab />}
        {tab === 'calendar' && <AcademicCalendarTab />}
        {tab === 'levels' && <GradeLevelsTab />}
        {tab === 'streams' && <StreamsTab />}
        {tab === 'classes' && <ClassesTab />}
        {tab === 'rooms' && <ClassroomsTab />}
        {tab === 'settings' && <SettingsTab />}
      </SchoolRequired>
    </div>
  )
}
