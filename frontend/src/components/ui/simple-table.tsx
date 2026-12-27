import type { ReactNode } from 'react'
import { cn } from '@/core/utils/cn'

export interface SimpleColumn<T> {
  key: string
  header: ReactNode
  cell: (row: T) => ReactNode
  className?: string
}

interface SimpleTableProps<T> {
  rows: T[] | undefined
  columns: SimpleColumn<T>[]
  rowKey: (row: T) => string
  empty: ReactNode
  loading?: boolean
}

/** Small client-side table for short reference lists (streams, rooms, classes). */
export function SimpleTable<T>({ rows, columns, rowKey, empty, loading }: SimpleTableProps<T>) {
  return (
    <div className="min-w-0 overflow-x-auto rounded-xl border bg-card">
      <table className="w-full text-sm">
        <thead className="border-b bg-muted/40">
          <tr>
            {columns.map((column) => (
              <th key={column.key} className={cn('px-4 py-3 text-left font-medium text-muted-foreground', column.className)}>
                {column.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {loading ? (
            <tr>
              <td colSpan={columns.length} className="px-4 py-8 text-center text-muted-foreground">…</td>
            </tr>
          ) : rows && rows.length > 0 ? (
            rows.map((row) => (
              <tr key={rowKey(row)} className="border-b last:border-0 hover:bg-muted/30">
                {columns.map((column) => (
                  <td key={column.key} className={cn('px-4 py-3 align-middle', column.className)}>
                    {column.cell(row)}
                  </td>
                ))}
              </tr>
            ))
          ) : (
            <tr>
              <td colSpan={columns.length} className="px-4 py-8 text-center text-muted-foreground">{empty}</td>
            </tr>
          )}
        </tbody>
      </table>
    </div>
  )
}
