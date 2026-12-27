import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'

export interface TrendPoint {
  label: string
  value: number
}

interface TrendLineChartProps {
  data: TrendPoint[]
  height?: number
  valueFormatter?: (value: number) => string
}

/** Animations are off: they cost frames on low-end phones and add nothing to the reading. Single-series trend (e.g. a child's average across terms). Import lazily: Recharts is a separate chunk. */
export default function TrendLineChart({ data, height = 240, valueFormatter }: TrendLineChartProps) {
  return (
    <ResponsiveContainer width="100%" height={height}>
      <LineChart data={data} margin={{ top: 8, right: 12, bottom: 0, left: -12 }}>
        <CartesianGrid strokeDasharray="3 3" stroke="var(--color-border)" vertical={false} />
        <XAxis dataKey="label" tick={{ fontSize: 12, fill: 'var(--color-muted-foreground)' }} tickLine={false} axisLine={false} />
        <YAxis tick={{ fontSize: 12, fill: 'var(--color-muted-foreground)' }} tickLine={false} axisLine={false} tickFormatter={valueFormatter} />
        <Tooltip
          formatter={(value) => (valueFormatter && typeof value === 'number' ? valueFormatter(value) : String(value))}
          contentStyle={{ background: 'var(--color-popover)', border: '1px solid var(--color-border)', borderRadius: 8 }}
        />
        <Line isAnimationActive={false} type="monotone" dataKey="value" stroke="var(--color-primary)" strokeWidth={2} dot={{ r: 3 }} />
      </LineChart>
    </ResponsiveContainer>
  )
}
