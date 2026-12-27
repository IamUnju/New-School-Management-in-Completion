import { SCHOOL_TIMEZONE, DEFAULT_CURRENCY } from '@/core/constants'

/** Money arrives from the API as a decimal string (never a float); format without losing precision. */
export function formatMoney(amount: string | number | null | undefined, currency = DEFAULT_CURRENCY, locale = 'sw-TZ') {
  if (amount === null || amount === undefined || amount === '') return '—'
  const value = typeof amount === 'number' ? amount : Number(amount)
  if (Number.isNaN(value)) return String(amount)
  return new Intl.NumberFormat(locale, {
    style: 'currency',
    currency,
    minimumFractionDigits: 0,
    maximumFractionDigits: 2,
  }).format(value)
}

export function formatDate(value: string | Date | null | undefined, locale = 'sw-TZ') {
  if (!value) return '—'
  const date = typeof value === 'string' ? new Date(value) : value
  return new Intl.DateTimeFormat(locale, { dateStyle: 'medium', timeZone: SCHOOL_TIMEZONE }).format(date)
}

export function formatDateTime(value: string | Date | null | undefined, locale = 'sw-TZ') {
  if (!value) return '—'
  const date = typeof value === 'string' ? new Date(value) : value
  return new Intl.DateTimeFormat(locale, { dateStyle: 'medium', timeStyle: 'short', timeZone: SCHOOL_TIMEZONE }).format(date)
}

/** Normalises a Tanzanian phone number to E.164 (+255...) — mirrors PhoneNumbers on the backend. */
export function normalizeTzPhone(raw: string): string | null {
  let cleaned = raw.replace(/[\s\-().]/g, '')
  if (cleaned.startsWith('00')) cleaned = `+${cleaned.slice(2)}`
  if (cleaned.startsWith('+')) return /^\+255[67]\d{8}$/.test(cleaned) ? cleaned : null
  if (cleaned.startsWith('255') && cleaned.length === 12) cleaned = `+${cleaned}`
  else if (cleaned.startsWith('0') && cleaned.length === 10) cleaned = `+255${cleaned.slice(1)}`
  else if (cleaned.length === 9 && /^[67]/.test(cleaned)) cleaned = `+255${cleaned}`
  else return null
  return /^\+255[67]\d{8}$/.test(cleaned) ? cleaned : null
}

/** Today's date (YYYY-MM-DD) in the school time zone. */
export function todayIso() {
  return new Intl.DateTimeFormat('en-CA', { timeZone: SCHOOL_TIMEZONE }).format(new Date())
}
