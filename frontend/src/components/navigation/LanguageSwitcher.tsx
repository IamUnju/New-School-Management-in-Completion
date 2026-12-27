import { useTranslation } from 'react-i18next'
import { Languages } from 'lucide-react'
import { Button } from '@/components/ui/button'

export function LanguageSwitcher() {
  const { i18n, t } = useTranslation()
  const next = i18n.language?.startsWith('sw') ? 'en' : 'sw'
  return (
    <Button variant="ghost" size="sm" onClick={() => i18n.changeLanguage(next)} aria-label={t('common.changeLanguage')}>
      <Languages />
      {next === 'en' ? 'English' : 'Kiswahili'}
    </Button>
  )
}
