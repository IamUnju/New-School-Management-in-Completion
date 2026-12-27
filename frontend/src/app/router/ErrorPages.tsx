import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Button } from '@/components/ui/button'

function ErrorPage({ code, titleKey, bodyKey }: { code: string; titleKey: string; bodyKey: string }) {
  const { t } = useTranslation()
  return (
    <div className="flex min-h-[60svh] flex-col items-center justify-center gap-3 text-center">
      <p className="text-5xl font-bold text-muted-foreground">{code}</p>
      <h1 className="text-xl font-semibold">{t(titleKey)}</h1>
      <p className="max-w-sm text-muted-foreground">{t(bodyKey)}</p>
      <Button asChild variant="outline">
        <Link to="/">{t('common.goHome')}</Link>
      </Button>
    </div>
  )
}

export function NotFoundPage() {
  return <ErrorPage code="404" titleKey="errors.notFoundTitle" bodyKey="errors.notFoundBody" />
}

export function ForbiddenPage() {
  return <ErrorPage code="403" titleKey="errors.forbiddenTitle" bodyKey="errors.forbiddenBody" />
}
