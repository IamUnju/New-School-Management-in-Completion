import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Tabs } from '@/components/ui/tabs'
import { PageHeader } from '@/components/forms/PageHeader'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { AnnouncementsTab } from '../components/AnnouncementsTab'
import { CalendarTab } from '../components/CalendarTab'
import { HolidaysTab } from '../components/HolidaysTab'

type Tab = 'calendar' | 'announcements' | 'holidays'
const TABS: Tab[] = ['calendar', 'announcements', 'holidays']

export default function EventsPage() {
  const { t } = useTranslation()
  useDocumentTitle(t('nav.events'))
  const [params, setParams] = useSearchParams()
  const requested = params.get('tab') as Tab | null
  const tab: Tab = requested && TABS.includes(requested) ? requested : 'calendar'
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.events')} description={t('events.intro')} />
      <SchoolRequired>
        <Tabs items={TABS.map((v) => ({ value: v, label: t(`events.tabs.${v}`) }))} value={tab}
              onChange={(value) => setParams({ tab: value }, { replace: true })} />
        {tab === 'calendar' && <CalendarTab />}
        {tab === 'announcements' && <AnnouncementsTab />}
        {tab === 'holidays' && <HolidaysTab />}
      </SchoolRequired>
    </div>
  )
}
