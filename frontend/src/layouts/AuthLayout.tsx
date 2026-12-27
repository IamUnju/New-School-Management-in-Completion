import { Outlet } from 'react-router'
import { useTranslation } from 'react-i18next'
import { GraduationCap } from 'lucide-react'
import { LanguageSwitcher } from '@/components/navigation/LanguageSwitcher'

export function AuthLayout() {
  const { t } = useTranslation()
  return (
    <div className="flex min-h-svh flex-col items-center justify-center gap-6 bg-muted/40 p-4">
      <div className="flex items-center gap-2">
        <GraduationCap className="size-8 text-primary" />
        <span className="text-lg font-semibold">{t('app.name')}</span>
      </div>
      <div className="w-full max-w-sm">
        <Outlet />
      </div>
      <LanguageSwitcher />
    </div>
  )
}
