import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Banknote, Landmark, Smartphone, TrendingUp } from 'lucide-react'
import { StatCard, StatGrid } from '@/components/ui/stat-card'
import { Skeleton } from '@/components/ui/skeleton'
import { todayIso } from '@/core/utils/format'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { accountingApi } from '../api/accountingApi'
import { useAccounts } from '../hooks/useAccountingQueries'
import { money, ReportView, SectionCard } from './AccountingUi'
import { JournalTable } from './JournalsTab'

/** Money held now (cash, bank, mobile money), this month's surplus, and the latest journals. */
export function OverviewTab() {
  const { t } = useTranslation()
  const school = useSchoolKey()
  const accounts = useAccounts()
  const today = todayIso()
  const monthStart = `${today.slice(0, 8)}01`
  const statement = useQuery({
    queryKey: ['accounting', school, 'report', 'month', monthStart],
    queryFn: () => accountingApi.report({ code: 'INCOME_STATEMENT', from: monthStart, to: today }),
    enabled: school !== 'none',
  })
  const journals = useQuery({
    queryKey: ['accounting', school, 'journals', 'latest'],
    queryFn: () => accountingApi.journals({ page: 0, size: 8 }),
    enabled: school !== 'none',
  })
  const balance = (code: string) => accounts.data?.find((a) => a.code === code)?.balance ?? 0
  const surplus = statement.data?.summary.find((f) => f.label.startsWith('Surplus'))?.value ?? 0
  return (
    <div className="grid gap-4">
      {accounts.isLoading ? <Skeleton className="h-24" /> : (
        <StatGrid>
          <StatCard icon={Landmark} label={t('accounting.cashAccounts.BANK')} value={money(balance('1010'))} highlight />
          <StatCard icon={Smartphone} label={t('accounting.cashAccounts.MOBILE')} value={money(balance('1020'))} />
          <StatCard icon={Banknote} label={t('accounting.cashAccounts.CASH')} value={money(balance('1000'))} />
          <StatCard icon={TrendingUp} label={t('accounting.surplusThisMonth')} value={money(surplus)} />
        </StatGrid>
      )}
      <div className="grid gap-4 xl:grid-cols-2">
        <SectionCard title={t('accounting.thisMonth')}>
          {statement.data ? <ReportView report={{ ...statement.data, summary: [] }} /> : <Skeleton className="h-40" />}
        </SectionCard>
        <SectionCard title={t('accounting.latestJournals')}>
          <JournalTable rows={journals.data?.content} loading={journals.isLoading} compact />
        </SectionCard>
      </div>
    </div>
  )
}
