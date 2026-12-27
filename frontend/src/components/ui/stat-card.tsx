import type { ReactNode } from 'react'
import type { LucideIcon } from 'lucide-react'
import { cn } from '@/core/utils/cn'

interface StatCardProps {
  label: string
  value: ReactNode
  icon: LucideIcon
  /** The one highlighted tile of a row: solid green with white text. */
  highlight?: boolean
  hint?: ReactNode
  className?: string
}

/** KPI tile: icon in a soft green square, big number, small uppercase label. */
export function StatCard({ label, value, icon: Icon, highlight, hint, className }: StatCardProps) {
  return (
    <div
      className={cn(
        'flex min-w-0 items-center gap-4 rounded-2xl border p-4 shadow-[0_1px_3px_rgb(16_24_40/0.06)] sm:p-5',
        highlight ? 'border-transparent bg-primary text-primary-foreground shadow-lg shadow-primary/25' : 'border-border/70 bg-card',
        className,
      )}
    >
      <span
        className={cn(
          'flex size-12 shrink-0 items-center justify-center rounded-xl',
          highlight ? 'bg-white/20 text-primary-foreground' : 'bg-primary-soft text-primary-strong',
        )}
      >
        <Icon className="size-6" />
      </span>
      <div className="min-w-0">
        <p className="truncate text-2xl font-bold tabular-nums tracking-tight">{value}</p>
        <p className={cn('truncate text-xs font-medium uppercase tracking-wide', highlight ? 'text-primary-foreground/85' : 'text-muted-foreground')}>
          {label}
        </p>
        {hint && <p className={cn('mt-0.5 truncate text-xs', highlight ? 'text-primary-foreground/80' : 'text-muted-foreground')}>{hint}</p>}
      </div>
    </div>
  )
}

/** Responsive row of stat cards (2 per row on phones, up to 4 on desktop). */
export function StatGrid({ children }: { children: ReactNode }) {
  return <div className="grid grid-cols-1 gap-3 min-[420px]:grid-cols-2 xl:grid-cols-4">{children}</div>
}
