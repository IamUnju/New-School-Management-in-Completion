import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { WifiOff } from 'lucide-react'
import { Skeleton } from '@/components/ui/skeleton'
import { problemMessage } from '@/core/api/axiosClient'
import { cn } from '@/core/utils/cn'
import type { PortalChild } from '../types'

/** Pills to switch between children (hidden when the account follows one child). */
export function ChildSwitcher({ list, selectedId, onSelect }: {
  list: PortalChild[]
  selectedId?: string
  onSelect: (studentId: string) => void
}) {
  const { t } = useTranslation()
  if (list.length < 2) return null
  return (
    <div role="tablist" aria-label={t('portal.chooseChild')} className="flex gap-2 overflow-x-auto pb-1">
      {list.map((child) => (
        <button
          key={child.studentId}
          type="button"
          role="tab"
          aria-selected={child.studentId === selectedId}
          onClick={() => onSelect(child.studentId)}
          className={cn(
            'shrink-0 rounded-full border bg-card px-3 py-1.5 text-left text-sm shadow-sm',
            child.studentId === selectedId && 'border-primary bg-primary text-primary-foreground',
          )}
        >
          <span className="block font-medium leading-tight">{child.fullName.split(' ')[0]}</span>
          <span className={cn('block text-xs leading-tight', child.studentId === selectedId ? 'text-primary-foreground/85' : 'text-muted-foreground')}>
            {child.className ?? '—'}
          </span>
        </button>
      ))}
    </div>
  )
}

/** Shown when the account is not linked to any child (or the student record is missing). */
export function NoChildren() {
  const { t } = useTranslation()
  return <Notice>{t('portal.noChildren')}</Notice>
}

export function Notice({ children, className }: { children: ReactNode; className?: string }) {
  return <p className={cn('rounded-xl border bg-card p-6 text-center text-sm text-muted-foreground', className)}>{children}</p>
}

/** Error line that says when the phone is offline (the service worker may still have shown cached data). */
export function LoadError({ error }: { error: unknown }) {
  const { t } = useTranslation()
  const offline = typeof navigator !== 'undefined' && !navigator.onLine
  return (
    <Notice className="flex items-center justify-center gap-2">
      {offline && <WifiOff className="size-4" />}
      {offline ? t('portal.offline') : problemMessage(error, t('common.failed'))}
    </Notice>
  )
}

export function CardsSkeleton({ count = 3 }: { count?: number }) {
  return (
    <div className="grid gap-3">
      {Array.from({ length: count }, (_, i) => <Skeleton key={i} className="h-24 w-full rounded-xl" />)}
    </div>
  )
}

/** A white section card with a small heading. */
export function Section({ title, action, children, className }: { title: string; action?: ReactNode; children: ReactNode; className?: string }) {
  return (
    <section className={cn('grid gap-3 rounded-xl border bg-card p-4 shadow-[0_1px_3px_rgb(16_24_40/0.06)]', className)}>
      <div className="flex items-center justify-between gap-2">
        <h2 className="text-sm font-semibold uppercase tracking-wide text-muted-foreground">{title}</h2>
        {action}
      </div>
      {children}
    </section>
  )
}

/** Small label / value line used inside portal cards. */
export function Fact({ label, value, strong }: { label: string; value: ReactNode; strong?: boolean }) {
  return (
    <div className="flex items-baseline justify-between gap-3 text-sm">
      <span className="text-muted-foreground">{label}</span>
      <span className={cn('text-right tabular-nums', strong && 'text-base font-semibold')}>{value}</span>
    </div>
  )
}
