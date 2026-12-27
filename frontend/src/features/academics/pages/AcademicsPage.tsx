import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Tabs } from '@/components/ui/tabs'
import { PageHeader } from '@/components/forms/PageHeader'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { ClassSubjectsTab } from '../components/ClassSubjectsTab'
import { SubjectsTab } from '../components/SubjectsTab'
import { CurriculumTab } from '../components/CurriculumTab'
import { CombinationsTab } from '../components/CombinationsTab'
import { TeachersTab } from '../components/TeachersTab'
import { ActivityCalendarTab } from '../components/ActivityCalendarTab'

const TABS = ['classSubjects', 'subjects', 'curriculum', 'combinations', 'teachers', 'calendar'] as const
type Tab = (typeof TABS)[number]

export default function AcademicsPage() {
  const { t } = useTranslation()
  const [params, setParams] = useSearchParams()
  const requested = params.get('tab') as Tab | null
  const tab: Tab = requested && TABS.includes(requested) ? requested : 'classSubjects'
  useDocumentTitle(t('nav.academics'))
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.academics')} description={t('academics.intro')} />
      <SchoolRequired>
        <Tabs items={TABS.map((value) => ({ value, label: t(`academics.tabs.${value}`) }))} value={tab}
              onChange={(value) => setParams({ tab: value }, { replace: true })} />
        {tab === 'classSubjects' && <ClassSubjectsTab />}
        {tab === 'subjects' && <SubjectsTab />}
        {tab === 'curriculum' && <CurriculumTab />}
        {tab === 'combinations' && <CombinationsTab />}
        {tab === 'teachers' && <TeachersTab />}
        {tab === 'calendar' && <ActivityCalendarTab />}
      </SchoolRequired>
    </div>
  )
}
