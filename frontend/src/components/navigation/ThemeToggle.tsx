import { useTranslation } from 'react-i18next'
import { Moon, Sun } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { useUiStore } from '@/core/hooks/useUiStore'

export function ThemeToggle() {
  const { t } = useTranslation()
  const { theme, setTheme } = useUiStore()
  const isDark = theme === 'dark' || (theme === 'system' && window.matchMedia('(prefers-color-scheme: dark)').matches)
  return (
    <Button variant="ghost" size="icon" onClick={() => setTheme(isDark ? 'light' : 'dark')} aria-label={t('common.toggleTheme')}>
      {isDark ? <Sun /> : <Moon />}
    </Button>
  )
}
