import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'

export interface BarPoint {
  label: string
  value: number
}

interface BarSeriesChartProps {
  data: BarPoint[]
  height?: number
  /** Horizontal bars suit long labels (grade levels, departments). */
  horizontal?: boolean
  valueFormatter?: (value: number) => string
  yDomain?: [number, number]
}

/**
 * One measure across categories or days. A single series needs no legend: the card title names it. Bars have
 * rounded data-ends and a small gap between them. Import lazily: Recharts is a separate chunk.
 */
export default function BarSeriesChart({ data, height = 240, horizontal, valueFormatter, yDomain }: BarSeriesChartProps) {
  const tick = { fontSize: 12, fill: 'var(--color-muted-foreground)' }
  const tooltip = (
    <Tooltip
      cursor={{ fill: 'var(--color-muted)' }}
      formatter={(value) => [valueFormatter && typeof value === 'number' ? valueFormatter(value) : String(value), '']}
      separator=""
      contentStyle={{ background: 'var(--color-popover)', border: '1px solid var(--color-border)', borderRadius: 8, color: 'var(--color-popover-foreground)' }}
    />
  )
  if (horizontal) {
    return (
      <ResponsiveContainer width="100%" height={Math.max(height, data.length * 32 + 24)}>
        <BarChart data={data} layout="vertical" margin={{ top: 4, right: 16, bottom: 0, left: 4 }} barCategoryGap={4}>
          <CartesianGrid strokeDasharray="3 3" stroke="var(--color-border)" horizontal={false} />
          <XAxis type="number" domain={yDomain} tick={tick} tickLine={false} axisLine={false} tickFormatter={valueFormatter} />
          <YAxis type="category" dataKey="label" width={96} tick={tick} tickLine={false} axisLine={false} />
          {tooltip}
          <Bar isAnimationActive={false} dataKey="value" fill="var(--color-primary)" radius={[0, 4, 4, 0]} maxBarSize={22} />
        </BarChart>
      </ResponsiveContainer>
    )
  }
  return (
    <ResponsiveContainer width="100%" height={height}>
      <BarChart data={data} margin={{ top: 8, right: 12, bottom: 0, left: -8 }} barCategoryGap={2}>
        <CartesianGrid strokeDasharray="3 3" stroke="var(--color-border)" vertical={false} />
        <XAxis dataKey="label" tick={tick} tickLine={false} axisLine={false} interval="preserveStartEnd" minTickGap={12} />
        <YAxis domain={yDomain} tick={tick} tickLine={false} axisLine={false} tickFormatter={valueFormatter} width={56} />
        {tooltip}
        <Bar isAnimationActive={false} dataKey="value" fill="var(--color-primary)" radius={[4, 4, 0, 0]} maxBarSize={28} />
      </BarChart>
    </ResponsiveContainer>
  )
}
