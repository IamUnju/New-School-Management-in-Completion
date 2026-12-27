import { useTranslation } from 'react-i18next'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { PageHeader } from '@/components/forms/PageHeader'
import { CardsSkeleton, ChildSwitcher, LoadError, NoChildren, Notice, Section } from '../components/PortalBits'
import { ReportCardDetails } from '../components/ReportCardDetails'
import { ResultsTrend } from '../components/ResultsTrend'
import { useChildReportCards, useSelectedChild } from '../hooks/usePortalQueries'

/** Published results only: the trend across terms and years, then every report card with its PDF. */
export default function PortalResultsPage() {
  const { t } = useTranslation()
  useDocumentTitle(t('portal.results.title'))
  const { children, list, selected, selectChild } = useSelectedChild()
  const cards = useChildReportCards(selected?.studentId)
  return (
    <div className="grid gap-4">
      <PageHeader title={t('portal.results.title')} description={selected ? selected.fullName : undefined} />
      <ChildSwitcher list={list} selectedId={selected?.studentId} onSelect={selectChild} />
      {children.isSuccess && list.length === 0 && <NoChildren />}
      {(children.isPending || cards.isPending) && selected !== undefined && <CardsSkeleton />}
      {cards.isError && <LoadError error={cards.error} />}
      {cards.data?.length === 0 && <Notice>{t('portal.results.none')}</Notice>}
      {cards.data && cards.data.length > 0 && selected && (
        <>
          <Section title={t('portal.results.trendTitle')}>
            <ResultsTrend cards={cards.data} />
          </Section>
          <div className="grid gap-3">
            {cards.data.map((card, i) => <ReportCardDetails key={card.id} studentId={selected.studentId} card={card} defaultOpen={i === 0} />)}
          </div>
        </>
      )}
    </div>
  )
}
