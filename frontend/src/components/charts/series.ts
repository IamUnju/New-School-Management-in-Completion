/** Up to eight categorical slots (CSS tokens --series-1…8), assigned in fixed order and never cycled. */
export const SERIES_COLORS = Array.from({ length: 8 }, (_, i) => `var(--series-${i + 1})`)
export const MAX_SERIES = SERIES_COLORS.length
