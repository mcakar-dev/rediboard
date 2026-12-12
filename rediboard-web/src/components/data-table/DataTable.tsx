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
}

export function DataTable<TData extends RowData>({
  columns,
  data,
  meta,
  virtualize = false,
  rowHeight = DEFAULT_ROW_HEIGHT_PX,
  overscan = DEFAULT_OVERSCAN_ROWS,
  scrollContainerRef,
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
      <thead>
        {table.getHeaderGroups().map((headerGroup) => (
          <tr key={headerGroup.id} className="border-b text-left">
            {headerGroup.headers.map((header) => (
              <th key={header.id} scope="col" className="px-3 py-2 font-medium">
                <table.FlexRender header={header} />
              </th>
            ))}
          </tr>
        ))}
      </thead>
      <tbody>
        {topSpacerHeight > 0 && (
          <tr aria-hidden="true" data-testid="table-top-spacer">
            <td colSpan={columnCount} style={{ height: `${topSpacerHeight}px`, padding: 0 }} />
          </tr>
        )}
        {visibleRows.map((row) => (
          <tr key={row.id} className="border-b last:border-0">
            {row.getAllCells().map((cell) => (
              <td key={cell.id} className="px-3 py-2">
                <table.FlexRender cell={cell} />
              </td>
            ))}
          </tr>
        ))}
        {bottomSpacerHeight > 0 && (
          <tr aria-hidden="true" data-testid="table-bottom-spacer">
            <td colSpan={columnCount} style={{ height: `${bottomSpacerHeight}px`, padding: 0 }} />
          </tr>
        )}
      </tbody>
    </table>
  )
}
