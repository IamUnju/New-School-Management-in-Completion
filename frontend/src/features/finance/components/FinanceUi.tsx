import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { ChevronLeft, ChevronRight, Search, X } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { formatMoney } from '@/core/utils/format'
import { studentsApi } from '@/features/students/api/studentsApi'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import type { Amount, InvoiceStatus, PaymentStatus } from '../types'

export function Money({ value, currency, className }: { value: Amount | undefined | null; currency?: string; className?: string }) {
  return <span className={`tabular-nums ${className ?? ''}`}>{formatMoney(value ?? 0, currency)}</span>
}

const INVOICE_VARIANT: Record<InvoiceStatus, 'default' | 'secondary' | 'destructive' | 'success' | 'outline'> = {
  DRAFT: 'outline', ISSUED: 'secondary', PARTIALLY_PAID: 'default', PAID: 'success', CANCELLED: 'outline',
}
const PAYMENT_VARIANT: Record<PaymentStatus, 'default' | 'secondary' | 'destructive' | 'success' | 'outline'> = {
  PENDING: 'secondary', CONFIRMED: 'success', FAILED: 'destructive', REVERSED: 'destructive',
}

export function InvoiceStatusBadge({ status }: { status: InvoiceStatus }) {
  const { t } = useTranslation()
  return <Badge variant={INVOICE_VARIANT[status]}>{t(`finance.invoiceStatus.${status}`)}</Badge>
}

export function PaymentStatusBadge({ status }: { status: PaymentStatus }) {
  const { t } = useTranslation()
  return <Badge variant={PAYMENT_VARIANT[status]}>{t(`finance.paymentStatus.${status}`)}</Badge>
}

export interface PickedStudent {
  id: string
  fullName: string
  admissionNumber: string
  className?: string
}

/** Search a student by name or admission number. */
export function StudentPicker({ value, onChange, id }: { value: PickedStudent | null; onChange: (s: PickedStudent | null) => void; id: string }) {
  const { t } = useTranslation()
  const school = useSchoolKey()
  const [q, setQ] = useState('')
  const results = useQuery({
    queryKey: ['students', school, 'picker', q],
    queryFn: () => studentsApi.search({ q, size: 8 }),
    enabled: school !== 'none' && q.trim().length >= 2,
  })
  if (value) {
    return (
      <div className="flex items-center justify-between gap-2 rounded-md border px-3 py-2 text-sm">
        <span><span className="font-medium">{value.fullName}</span> <span className="text-muted-foreground">· {value.admissionNumber}{value.className ? ` · ${value.className}` : ''}</span></span>
        <Button type="button" size="icon" variant="ghost" aria-label={t('common.remove')} onClick={() => onChange(null)}><X /></Button>
      </div>
    )
  }
  return (
    <div className="relative">
      <Search className="pointer-events-none absolute left-2.5 top-2.5 size-4 text-muted-foreground" />
      <Input id={id} className="pl-8" value={q} placeholder={t('finance.searchStudent')} autoComplete="off" onChange={(e) => setQ(e.target.value)} />
      {q.trim().length >= 2 && (
        <ul className="absolute z-50 mt-1 max-h-64 w-full overflow-auto rounded-md border bg-popover shadow-md">
          {results.data?.content.length === 0 && <li className="px-3 py-2 text-sm text-muted-foreground">{t('common.noResults')}</li>}
          {results.data?.content.map((s) => (
            <li key={s.id}>
              <button type="button" className="w-full px-3 py-2 text-left text-sm hover:bg-muted"
                      onClick={() => { onChange({ id: s.id, fullName: s.fullName, admissionNumber: s.admissionNumber, className: s.className }); setQ('') }}>
                <span className="font-medium">{s.fullName}</span> <span className="text-muted-foreground">· {s.admissionNumber}{s.className ? ` · ${s.className}` : ''}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

export function Pager({ page, totalPages, total, onChange }: { page: number; totalPages: number; total: number; onChange: (page: number) => void }) {
  const { t } = useTranslation()
  if (totalPages <= 1) return null
  return (
    <div className="flex items-center justify-end gap-2 text-sm text-muted-foreground">
      <span>{t('common.pageOf', { page: page + 1, total: totalPages, count: total })}</span>
      <Button size="icon" variant="outline" aria-label={t('common.previous')} disabled={page === 0} onClick={() => onChange(page - 1)}><ChevronLeft /></Button>
      <Button size="icon" variant="outline" aria-label={t('common.next')} disabled={page >= totalPages - 1} onClick={() => onChange(page + 1)}><ChevronRight /></Button>
    </div>
  )
}

export function SummaryCard({ label, children, tone }: { label: string; children: React.ReactNode; tone?: 'danger' | 'success' }) {
  const color = tone === 'danger' ? 'text-destructive' : tone === 'success' ? 'text-success' : ''
  return (
    <div className="rounded-xl border bg-card p-4">
      <div className="text-xs text-muted-foreground">{label}</div>
      <div className={`mt-1 text-lg font-semibold ${color}`}>{children}</div>
    </div>
  )
}
