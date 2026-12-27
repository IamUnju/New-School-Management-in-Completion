import { useTranslation } from 'react-i18next'
import { Badge } from '@/components/ui/badge'
import { cn } from '@/core/utils/cn'
import { useStudentPhoto } from '../hooks/useStudentQueries'
import type { StudentStatus } from '../types'

const statusVariant: Record<StudentStatus, 'success' | 'secondary' | 'destructive' | 'outline'> = {
  ACTIVE: 'success',
  SUSPENDED: 'destructive',
  GRADUATED: 'secondary',
  TRANSFERRED_OUT: 'outline',
  DROPPED: 'outline',
}

export function StudentStatusBadge({ status }: { status: StudentStatus }) {
  const { t } = useTranslation()
  return <Badge variant={statusVariant[status]}>{t(`students.status.${status}`)}</Badge>
}

/** Photo (loaded with the session token) or initials. */
export function StudentAvatar({ id, name, hasPhoto, version = '', size = 'sm' }: {
  id: string; name: string; hasPhoto: boolean; version?: string; size?: 'sm' | 'lg'
}) {
  const photo = useStudentPhoto(id, hasPhoto, version)
  const initials = name.split(' ').filter(Boolean).slice(0, 2).map((part) => part[0]?.toUpperCase()).join('')
  const box = size === 'lg' ? 'size-20 text-2xl' : 'size-9 text-sm'
  if (photo.data) {
    return <img src={photo.data} alt={name} className={cn('shrink-0 rounded-full object-cover', box)} />
  }
  return (
    <span aria-hidden className={cn('flex shrink-0 items-center justify-center rounded-full bg-primary/10 font-semibold text-primary', box)}>
      {initials}
    </span>
  )
}

export function Stat({ label, value, tone }: { label: string; value: number | string; tone?: 'good' | 'bad' | 'warn' }) {
  return (
    <div className="rounded-lg border bg-card px-3 py-2">
      <p className="text-xs text-muted-foreground">{label}</p>
      <p className={cn('text-lg font-semibold', tone === 'good' && 'text-success', tone === 'bad' && 'text-destructive',
        tone === 'warn' && 'text-amber-600 dark:text-amber-400')}>{value}</p>
    </div>
  )
}
