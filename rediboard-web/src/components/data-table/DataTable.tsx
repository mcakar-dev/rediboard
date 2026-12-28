import type { RefObject } from 'react'
import { useTable, type ColumnDef, type RowData } from '@tanstack/react-table'
import { useVirtualWindow } from '@/hooks/useVirtualWindow'
import { dataTableFeatures } from './tableFeatures'

export const VIRTUALIZATION_THRESHOLD = 100
const DEFAULT_ROW_HEIGHT_PX = 37
const DEFAULT_OVERSCAN_ROWS = 10

export interface DataTableProps<TData extends RowData> {
  columns: ColumnDef<typeof dataTableFeatures, TData>[]
  data: TData[]
  meta?: Record<string, unknown>
  virtualize?: boolean
  rowHeight?: number
  overscan?: number
  scrollContainerRef?: RefObject<HTMLElement | null>
  getRowClassName?: (row: TData) => string
}

export function DataTable<TData extends RowData>({
  columns,
  data,
  meta,
  virtualize = false,
  rowHeight = DEFAULT_ROW_HEIGHT_PX,
  overscan = DEFAULT_OVERSCAN_ROWS,
  scrollContainerRef,
  getRowClassName,
}: DataTableProps<TData>) {
  const table = useTable({ features: dataTableFeatures, columns, data, meta })
  const rows = table.getRowModel().rows
  const { isVirtualized, startIndex, endIndex, topSpacerHeight, bottomSpacerHeight } =
    useVirtualWindow({
      itemCount: rows.length,
      threshold: VIRTUALIZATION_THRESHOLD,
      rowHeight,
      overscan,
      enabled: virtualize,
      scrollContainerRef,
    })

  const visibleRows = isVirtualized ? rows.slice(startIndex, endIndex) : rows
  const columnCount = table.getAllColumns().length

  return (
    <table className="w-full border-collapse text-sm">
      <thead className="sticky top-0 z-10 bg-neutral-50/95 backdrop-blur-xs dark:bg-neutral-900/95">
        {table.getHeaderGroups().map((headerGroup) => (
          <tr
            key={headerGroup.id}
            className="border-b border-neutral-200 text-left text-xs uppercase tracking-wider text-neutral-500 dark:border-neutral-800 dark:text-neutral-400"
          >
            {headerGroup.headers.map((header) => (
              <th key={header.id} scope="col" className="whitespace-nowrap px-2.5 py-2.5 font-medium">
                <table.FlexRender header={header} />
              </th>
            ))}
          </tr>
        ))}
      </thead>
      <tbody className="divide-y divide-neutral-200 bg-white dark:divide-neutral-800 dark:bg-neutral-900">
        {topSpacerHeight > 0 && (
          <tr aria-hidden="true" data-testid="table-top-spacer">
            <td colSpan={columnCount} style={{ height: `${topSpacerHeight}px`, padding: 0 }} />
          </tr>
        )}
        {visibleRows.map((row) => {
          const customRowClassName = getRowClassName ? getRowClassName(row.original) : ''
          return (
            <tr
              key={row.id}
              className={`transition-colors hover:bg-neutral-50 dark:hover:bg-neutral-800/60 ${customRowClassName}`.trim()}
            >
              {row.getAllCells().map((cell) => (
                <td key={cell.id} className="px-2.5 py-2">
                  <table.FlexRender cell={cell} />
                </td>
              ))}
            </tr>
          )
        })}
        {bottomSpacerHeight > 0 && (
          <tr aria-hidden="true" data-testid="table-bottom-spacer">
            <td colSpan={columnCount} style={{ height: `${bottomSpacerHeight}px`, padding: 0 }} />
          </tr>
        )}
      </tbody>
    </table>
  )
}
