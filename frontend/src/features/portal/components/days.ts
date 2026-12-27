import { SCHOOL_TIMEZONE } from '@/core/constants'

/** ISO day of week (1 = Monday) today in the school time zone. */
export function todayDayOfWeek(): number {
  const name = new Intl.DateTimeFormat('en-US', { weekday: 'short', timeZone: SCHOOL_TIMEZONE }).format(new Date())
  return ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].indexOf(name) + 1
}
