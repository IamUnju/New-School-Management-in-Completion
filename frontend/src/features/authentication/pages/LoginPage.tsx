import { useState } from 'react'
import { Navigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { cn } from '@/core/utils/cn'
import { useIsAuthenticated } from '@/core/auth/authStore'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { PasswordLoginForm } from '../components/PasswordLoginForm'
import { OtpLoginForm } from '../components/OtpLoginForm'

type Mode = 'password' | 'otp'

export default function LoginPage() {
  const { t } = useTranslation()
  const [mode, setMode] = useState<Mode>('password')
  const authenticated = useIsAuthenticated()
  useDocumentTitle(t('auth.signIn'))

  if (authenticated) return <Navigate to="/" replace />

  return (
    <Card>
      <CardHeader>
        <CardTitle>{t('auth.welcome')}</CardTitle>
        <CardDescription>{mode === 'password' ? t('auth.passwordIntro') : t('auth.otpIntro')}</CardDescription>
      </CardHeader>
      <CardContent className="grid gap-5">
        <div className="grid grid-cols-2 rounded-lg bg-muted p-1 text-sm" role="tablist">
          {(['password', 'otp'] as const).map((m) => (
            <button
              key={m}
              type="button"
              role="tab"
              aria-selected={mode === m}
              onClick={() => setMode(m)}
              className={cn('rounded-md py-1.5 font-medium text-muted-foreground', mode === m && 'bg-background text-foreground shadow-xs')}
            >
              {t(m === 'password' ? 'auth.tabPassword' : 'auth.tabOtp')}
            </button>
          ))}
        </div>
        {mode === 'password' ? <PasswordLoginForm /> : <OtpLoginForm />}
      </CardContent>
    </Card>
  )
}
