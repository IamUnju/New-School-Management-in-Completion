import { lazy, Suspense } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import {
  BookOpenCheck, CalendarCheck, CalendarClock, ChevronRight, GraduationCap, Hash, Megaphone, Wallet,
} from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Skeleton } from '@/components/ui/skeleton'
import { StatCard, StatGrid } from '@/components/ui/stat-card'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { formatMoney } from '@/core/utils/format'
import { CalendarList } from '../components/CalendarList'
import { CardsSkeleton, ChildSwitcher, LoadError, NoChildren, Section } from '../components/PortalBits'
import { useChildOverview, useSelectedChild } from '../hooks/usePortalQueries'
import type { ChildOverview } from '../types'

const TrendLineChart = lazy(() => import('@/components/charts/TrendLineChart'))

export type PortalKind = 'parent' | 'student'

/** Home of the parent and student portals: the child at a glance (class, attendance, balance, exam number, results). */
export default function PortalHomePage({ portal }: { portal: PortalKind }) {
  const { t } = useTranslation()
  useDocumentTitle(t(`portals.${portal}.title`))
  const { children, list, selected, selectChild } = useSelectedChild()
  const overview = useChildOverview(selected?.studentId)

  return (
    <div className="grid gap-4">
      <div className="dark text-foreground">
        <h1 className="text-xl font-bold">{selected ? selected.fullName : t(`portals.${portal}.title`)}</h1>
        <p className="text-sm text-muted-foreground">
          {selected?.className ? `${selected.className} · ${selected.admissionNumber}` : t(`portals.${portal}.intro`)}
        </p>
      </div>
      <ChildSwitcher list={list} selectedId={selected?.studentId} onSelect={selectChild} />
      {children.isPending && <CardsSkeleton />}
      {children.isError && <LoadError error={children.error} />}
      {children.isSuccess && list.length === 0 && <NoChildren />}
      {overview.isError && <LoadError error={overview.error} />}
      {overview.isPending && selected && <CardsSkeleton count={4} />}
      {overview.data && <Overview data={overview.data} portal={portal} />}
    </div>
  )
}

function Overview({ data, portal }: { data: ChildOverview; portal: PortalKind }) {
  const { t, i18n } = useTranslation()
  const base = `/${portal}`
  const activeNumber = data.examNumbers.find((n) => n.status === 'ACTIVE' && ['REGISTRATION_OPEN', 'IN_PROGRESS', 'MARKING'].includes(n.examinationStatus))
    ?? data.examNumbers.find((n) => n.status === 'ACTIVE')
  const balance = Number(data.fees.balance)
  const latest = data.results.at(-1)
  const attendance = data.attendance?.percent != null ? `${Number(data.attendance.percent).toFixed(0)}%` : '—'
  const trend = data.results.filter((r) => r.average != null).map((r) => ({ label: r.examinationName, value: Number(r.average) }))

  return (
    <>
      <StatGrid>
        <StatCard icon={Wallet} highlight={balance > 0} label={t('portal.home.balance')}
                  value={formatMoney(data.fees.balance, data.fees.currencyCode, i18n.language)}
                  hint={data.fees.percentPaid != null ? t('portal.home.termPaid', { percent: Number(data.fees.percentPaid).toFixed(0) }) : undefined} />
        <StatCard icon={CalendarCheck} label={t('portal.home.attendance')} value={attendance}
                  hint={data.attendance ? t('portal.home.daysAbsent', { count: data.attendance.absent }) : data.termName ?? undefined} />
        <StatCard icon={Hash} label={t('portal.home.examNumber')} value={activeNumber?.number ?? '—'}
                  hint={activeNumber ? activeNumber.examinationName : t('portal.home.noExamNumber')} />
        <StatCard icon={GraduationCap} label={t('portal.home.latestAverage')}
                  value={latest?.average != null ? `${Number(latest.average).toFixed(1)}%` : (latest?.grade ?? '—')}
                  hint={latest ? [latest.division && t('portal.home.division', { division: latest.division }),
                    latest.classPosition && t('portal.home.position', { position: latest.classPosition, size: latest.classSize ?? '?' })]
                    .filter(Boolean).join(' · ') || latest.examinationName : t('portal.home.noResults')} />
      </StatGrid>

      {portal === 'parent' && balance > 0 && (
        <Link to={`${base}/fees`} className="flex items-center justify-between gap-3 rounded-xl border border-primary/40 bg-primary-soft p-4 text-primary-strong">
          <span>
            <span className="block font-semibold">{t('portal.home.payNow')}</span>
            <span className="text-sm">{t('portal.home.controlNumber', { control: data.fees.controlNumber ?? '—' })}</span>
          </span>
          <ChevronRight className="size-5" />
        </Link>
      )}

      {trend.length >= 2 && (
        <Section title={t('portal.home.trend')} action={<Link to={`${base}/results`} className="text-sm font-medium text-primary-strong">{t('portals.openPage')}</Link>}>
          <Suspense fallback={<Skeleton className="h-44 w-full" />}>
            <TrendLineChart data={trend} height={180} valueFormatter={(v) => `${Math.round(v)}%`} />
          </Suspense>
        </Section>
      )}

      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <QuickLink to={`${base}/timetable`} icon={CalendarClock} label={t('portal.links.timetable')} />
        <QuickLink to={`${base}/assignments`} icon={BookOpenCheck} label={t('portal.links.assignments')} />
        <QuickLink to={`${base}/results`} icon={GraduationCap} label={t('portal.links.results')} />
        <QuickLink to={`${base}/events`} icon={Megaphone} label={t('portal.links.events')}
                   badge={data.activeAnnouncements > 0 ? data.activeAnnouncements : undefined} />
      </div>

      <Section title={t('portal.home.upcoming')} action={<Link to={`${base}/events`} className="text-sm font-medium text-primary-strong">{t('portals.openPage')}</Link>}>
        <CalendarList items={data.upcoming} compact />
      </Section>
    </>
  )
}

function QuickLink({ to, icon: Icon, label, badge }: { to: string; icon: typeof Wallet; label: string; badge?: number }) {
  return (
    <Link to={to} className="relative flex flex-col items-center gap-1.5 rounded-xl border bg-card p-3 text-center text-sm font-medium shadow-sm">
      <span className="flex size-10 items-center justify-center rounded-lg bg-primary-soft text-primary-strong"><Icon className="size-5" /></span>
      {label}
      {badge !== undefined && <Badge className="absolute right-2 top-2">{badge}</Badge>}
    </Link>
  )
}
