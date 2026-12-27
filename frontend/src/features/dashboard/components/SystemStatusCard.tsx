import { useTranslation } from 'react-i18next'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Badge } from '@/components/ui/badge'
import { Skeleton } from '@/components/ui/skeleton'
import { formatDateTime } from '@/core/utils/format'
import { useSystemPing } from '../hooks/useSystemPing'

export function SystemStatusCard() {
  const { t, i18n } = useTranslation()
  const ping = useSystemPing()
  return (
    <Card>
      <CardHeader>
        <CardTitle>{t('dashboard.systemStatus')}</CardTitle>
        <CardDescription>{t('dashboard.systemStatusHint')}</CardDescription>
      </CardHeader>
      <CardContent>
        {ping.isLoading ? (
          <Skeleton className="h-6 w-40" />
        ) : ping.isError ? (
          <Badge variant="destructive">{t('dashboard.apiUnreachable')}</Badge>
        ) : (
          <div className="flex flex-wrap items-center gap-3 text-sm">
            <Badge variant="success">{ping.data?.status}</Badge>
            <span className="text-muted-foreground">v{ping.data?.version}</span>
            <span className="text-muted-foreground">{formatDateTime(ping.data?.serverTime, i18n.language === 'en' ? 'en-TZ' : 'sw-TZ')}</span>
          </div>
        )}
      </CardContent>
    </Card>
  )
}
