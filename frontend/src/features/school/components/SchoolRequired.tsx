import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { Building2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { useAuthStore } from '@/core/auth/authStore'

/** Super Administrators must pick a school before school-level screens make sense. */
export function SchoolRequired({ children }: { children: ReactNode }) {
  const { t } = useTranslation()
  const user = useAuthStore((state) => state.user)
  const selected = useAuthStore((state) => state.selectedSchoolId)
  if (user?.superAdministrator && !selected && !user.schoolId) {
    return (
      <Card>
        <CardHeader className="items-start gap-3">
          <Building2 className="size-6 text-primary" />
          <CardTitle>{t('platform.selectSchoolTitle')}</CardTitle>
          <CardDescription>{t('platform.selectSchoolBody')}</CardDescription>
          <Button asChild variant="outline">
            <Link to="/platform/schools">{t('nav.schools')}</Link>
          </Button>
        </CardHeader>
      </Card>
    )
  }
  return <>{children}</>
}
