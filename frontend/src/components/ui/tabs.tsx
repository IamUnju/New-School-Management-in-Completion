import { cn } from '@/core/utils/cn'

export interface TabItem<T extends string> {
  value: T
  label: string
}

interface TabsProps<T extends string> {
  items: TabItem<T>[]
  value: T
  onChange: (value: T) => void
  className?: string
}

/** Pill tab bar on a white card (scrolls horizontally on narrow phones). */
export function Tabs<T extends string>({ items, value, onChange, className }: TabsProps<T>) {
  return (
    <div role="tablist" className={cn('flex max-w-full gap-1 overflow-x-auto rounded-xl border bg-card p-1 shadow-sm', className)}>
      {items.map((item) => (
        <button
          key={item.value}
          type="button"
          role="tab"
          aria-selected={item.value === value}
          onClick={() => onChange(item.value)}
          className={cn(
            'whitespace-nowrap rounded-lg px-3 py-1.5 text-sm font-medium text-muted-foreground transition-colors hover:bg-muted hover:text-foreground',
            item.value === value && 'bg-primary text-primary-foreground shadow-sm hover:bg-primary hover:text-primary-foreground',
          )}
        >
          {item.label}
        </button>
      ))}
    </div>
  )
}
