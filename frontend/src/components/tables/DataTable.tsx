import { flexRender, getCoreRowModel, useReactTable, type ColumnDef, type SortingState } from '@tanstack/react-table'
import { useTranslation } from 'react-i18next'
import { ChevronLeft, ChevronRight, ArrowUpDown } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import type { PageResponse } from '@/core/api/types'

interface DataTableProps<T> {
  columns: ColumnDef<T, unknown>[]
  page: PageResponse<T> | undefined
  isLoading?: boolean
  sorting?: SortingState
  onSortingChange?: (sorting: SortingState) => void
  onPageChange?: (page: number) => void
}

/** Server-side paginated/sorted table on top of TanStack Table. Pagination state lives in the URL or parent. */
export function DataTable<T>({ columns, page, isLoading, sorting = [], onSortingChange, onPageChange }: DataTableProps<T>) {
  const { t } = useTranslation()
  // TanStack Table returns non-memoisable functions by design; the React Compiler lint rule is not applicable here.
  // eslint-disable-next-line react-hooks/incompatible-library
  const table = useReactTable({
    data: page?.content ?? [],
    columns,
    getCoreRowModel: getCoreRowModel(),
    manualPagination: true,
    manualSorting: true,
    pageCount: page?.totalPages ?? 0,
    state: { sorting },
    onSortingChange: (updater) => {
      const next = typeof updater === 'function' ? updater(sorting) : updater
      onSortingChange?.(next)
    },
  })

  return (
    <div className="min-w-0 rounded-xl border bg-card">
      <div className="overflow-x-auto">
        <table className="w-full text-sm">
          <thead className="border-b bg-muted/40">
            {table.getHeaderGroups().map((group) => (
              <tr key={group.id}>
                {group.headers.map((header) => (
                  <th key={header.id} className="px-4 py-3 text-left font-medium text-muted-foreground">
                    {header.isPlaceholder ? null : header.column.getCanSort() ? (
                      <button className="inline-flex items-center gap-1" onClick={header.column.getToggleSortingHandler()}>
                        {flexRender(header.column.columnDef.header, header.getContext())}
                        <ArrowUpDown className="size-3" />
                      </button>
                    ) : (
                      flexRender(header.column.columnDef.header, header.getContext())
                    )}
                  </th>
                ))}
              </tr>
            ))}
          </thead>
          <tbody>
            {isLoading
              ? Array.from({ length: 5 }).map((_, i) => (
                  <tr key={i} className="border-b last:border-0">
                    {columns.map((_c, j) => (
                      <td key={j} className="px-4 py-3">
                        <Skeleton className="h-4 w-full" />
                      </td>
                    ))}
                  </tr>
                ))
              : table.getRowModel().rows.map((row) => (
                  <tr key={row.id} className="border-b last:border-0 hover:bg-muted/30">
                    {row.getVisibleCells().map((cell) => (
                      <td key={cell.id} className="px-4 py-3">
                        {flexRender(cell.column.columnDef.cell, cell.getContext())}
                      </td>
                    ))}
                  </tr>
                ))}
            {!isLoading && table.getRowModel().rows.length === 0 && (
              <tr>
                <td colSpan={columns.length} className="px-4 py-10 text-center text-muted-foreground">
                  {t('common.noResults')}
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
      {page && page.totalPages > 1 && (
        <div className="flex items-center justify-between gap-2 border-t px-4 py-3 text-sm text-muted-foreground">
          <span>{t('common.pageOf', { page: page.page + 1, total: page.totalPages, count: page.totalElements })}</span>
          <div className="flex gap-2">
            <Button variant="outline" size="sm" disabled={page.first} onClick={() => onPageChange?.(page.page - 1)}>
              <ChevronLeft /> {t('common.previous')}
            </Button>
            <Button variant="outline" size="sm" disabled={page.last} onClick={() => onPageChange?.(page.page + 1)}>
              {t('common.next')} <ChevronRight />
            </Button>
          </div>
        </div>
      )}
    </div>
  )
}
