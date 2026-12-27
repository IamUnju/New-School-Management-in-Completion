export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api/v1'
export const SCHOOL_TIMEZONE = 'Africa/Dar_es_Salaam'
export const DEFAULT_CURRENCY = 'TZS'
export const SUPPORTED_LANGUAGES = ['sw', 'en'] as const
export type Language = (typeof SUPPORTED_LANGUAGES)[number]
export const DEFAULT_LANGUAGE: Language = 'sw'
export const SCHOOL_HEADER = 'X-School-Id'
export const DEFAULT_PAGE_SIZE = 20
