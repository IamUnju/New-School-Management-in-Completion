import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'
import LanguageDetector from 'i18next-browser-languagedetector'
import en from '@/locales/en/common.json'
import sw from '@/locales/sw/common.json'
import { DEFAULT_LANGUAGE, SUPPORTED_LANGUAGES } from '@/core/constants'

void i18n
  .use(LanguageDetector)
  .use(initReactI18next)
  .init({
    resources: { en: { translation: en }, sw: { translation: sw } },
    supportedLngs: [...SUPPORTED_LANGUAGES],
    fallbackLng: DEFAULT_LANGUAGE,
    nonExplicitSupportedLngs: true,
    interpolation: { escapeValue: false },
    detection: {
      // Kiswahili unless the user picked another language before (navigator language is ignored on purpose)
      order: ['localStorage'],
      lookupLocalStorage: 'sms-language',
      caches: ['localStorage'],
    },
  })

i18n.on('languageChanged', (lng) => {
  document.documentElement.lang = lng
})

export default i18n
