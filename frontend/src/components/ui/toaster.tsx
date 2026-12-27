import { CheckCircle2, XCircle } from 'lucide-react'
import { useToastStore } from '@/core/hooks/useToast'
import { cn } from '@/core/utils/cn'

export function Toaster() {
  const { toasts, dismiss } = useToastStore()
  return (
    <div className="pointer-events-none fixed inset-x-0 bottom-20 z-[60] flex flex-col items-center gap-2 px-4 sm:bottom-6 sm:items-end" aria-live="polite">
      {toasts.map((t) => (
        <button
          key={t.id}
          type="button"
          onClick={() => dismiss(t.id)}
          className={cn(
            'pointer-events-auto flex w-full max-w-sm items-center gap-2 rounded-lg border bg-popover px-4 py-3 text-left text-sm shadow-lg',
            t.tone === 'error' && 'border-destructive/50',
          )}
        >
          {t.tone === 'success' ? <CheckCircle2 className="size-4 text-success" /> : <XCircle className="size-4 text-destructive" />}
          {t.message}
        </button>
      ))}
    </div>
  )
}
