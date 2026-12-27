import { MAX_SERIES, SERIES_COLORS } from './series'
import { CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'

export interface LineSeries {
  key: string
  label: string
}

interface MultiLineChartProps {
  /** One object per x position: { label, [series.key]: number | null } */
  data: Record<string, string | number | null>[]
  series: LineSeries[]
  height?: number
  yDomain?: [number, number]
  valueFormatter?: (value: number) => string
}


/**
 * Several series over the same axis (e.g. subject percentages across terms). One y-scale only; the legend is always
 * shown so identity never rests on colour alone. Import lazily: Recharts is a separate chunk.
 */
export default function MultiLineChart({ data, series, height = 260, yDomain, valueFormatter }: MultiLineChartProps) {
  const shown = series.slice(0, MAX_SERIES)
  return (
    <ResponsiveContainer width="100%" height={height}>
      <LineChart data={data} margin={{ top: 8, right: 12, bottom: 0, left: -12 }}>
        <CartesianGrid strokeDasharray="3 3" stroke="var(--color-border)" vertical={false} />
        <XAxis dataKey="label" tick={{ fontSize: 12, fill: 'var(--color-muted-foreground)' }} tickLine={false} axisLine={false} />
        <YAxis domain={yDomain} tick={{ fontSize: 12, fill: 'var(--color-muted-foreground)' }} tickLine={false} axisLine={false}
               tickFormatter={valueFormatter} />
        <Tooltip
          formatter={(value) => (valueFormatter && typeof value === 'number' ? valueFormatter(value) : String(value))}
          contentStyle={{ background: 'var(--color-popover)', border: '1px solid var(--color-border)', borderRadius: 8, color: 'var(--color-popover-foreground)' }}
        />
        <Legend iconType="plainline" wrapperStyle={{ fontSize: 12, color: 'var(--color-foreground)' }} />
        {shown.map((s, i) => (
          <Line isAnimationActive={false} key={s.key} type="monotone" dataKey={s.key} name={s.label} stroke={SERIES_COLORS[i]} strokeWidth={2}
                dot={{ r: 4, strokeWidth: 2, stroke: 'var(--color-card)' }} activeDot={{ r: 5 }} connectNulls />
        ))}
      </LineChart>
    </ResponsiveContainer>
  )
}
