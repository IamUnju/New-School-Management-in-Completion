import * as React from 'react'
import { cn } from '@/core/utils/cn'

/** Native select styled like shadcn inputs: accessible and light on low-end phones. */
function Select({ className, ...props }: React.ComponentProps<'select'>) {
  return (
    <select
      data-slot="select"
      className={cn(
        'flex h-10 w-full rounded-md border border-input bg-transparent px-3 py-2 text-base shadow-xs outline-none md:text-sm',
        'focus-visible:border-ring focus-visible:ring-[3px] focus-visible:ring-ring/50 disabled:opacity-50',
        'aria-invalid:border-destructive dark:bg-input/30',
        className,
      )}
      {...props}
    />
  )
}

export { Select }
