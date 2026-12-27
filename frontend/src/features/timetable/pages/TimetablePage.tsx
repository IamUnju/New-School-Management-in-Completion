import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Tabs } from '@/components/ui/tabs'
import { PageHeader } from '@/components/forms/PageHeader'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { useMyTimetable } from '../hooks/useTimetableQueries'
import { TimetableGridView } from '../components/TimetableGridView'
import { ViewTab } from '../components/ViewTab'
import { VersionsTab } from '../components/VersionsTab'
import { ChangesTab, PeriodsTab, RoomsTab } from '../components/SetupTabs'

type Tab = 'view' | 'mine' | 'versions' | 'periods' | 'rooms' | 'changes'

export default function TimetablePage() {
  const { t } = useTranslation()
  const { can, user } = usePermissions()
  const manage = can(Permissions.TIMETABLE_MANAGE)
  const [params, setParams] = useSearchParams()
  useDocumentTitle(t('nav.timetable'))
  const tabs: Tab[] = manage ? ['view', 'versions', 'periods', 'rooms', 'changes', 'mine'] : ['mine', 'view', 'changes']
  const requested = params.get('tab') as Tab | null
  const tab: Tab = requested && tabs.includes(requested) ? requested : tabs[0]
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.timetable')} description={t('timetable.intro')} />
      <SchoolRequired>
        <Tabs items={tabs.map((value) => ({ value, label: t(`timetable.tabs.${value}`) }))} value={tab}
              onChange={(value) => setParams({ tab: value }, { replace: true })} />
        {tab === 'view' && <ViewTab />}
        {tab === 'versions' && <VersionsTab />}
        {tab === 'periods' && <PeriodsTab />}
        {tab === 'rooms' && <RoomsTab />}
        {tab === 'changes' && <ChangesTab />}
        {tab === 'mine' && <MineTab enabled={Boolean(user && !user.superAdministrator)} />}
      </SchoolRequired>
    </div>
  )
}

function MineTab({ enabled }: { enabled: boolean }) {
  const { t } = useTranslation()
  const mine = useMyTimetable(enabled)
  if (!enabled) return <p className="text-muted-foreground">{t('timetable.mineNotStaff')}</p>
  if (mine.isError) return <p className="text-muted-foreground">{problemMessage(mine.error, t('common.failed'))}</p>
  if (!mine.data) return <p className="text-muted-foreground">{t('common.pleaseWait')}</p>
  return (
    <div className="grid gap-3">
      <h3 className="text-lg font-semibold">{mine.data.title} · {mine.data.versionName}</h3>
      <TimetableGridView grid={mine.data} />
    </div>
  )
}
