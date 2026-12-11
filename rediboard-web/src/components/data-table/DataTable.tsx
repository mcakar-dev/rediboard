import { type RefObject, useEffect, useState } from 'react'
import { useTable, type ColumnDef, type RowData } from '@tanstack/react-table'
import { dataTableFeatures } from './tableFeatures'

export const VIRTUALIZATION_THRESHOLD = 100
const DEFAULT_ROW_HEIGHT_PX = 37
const DEFAULT_OVERSCAN_ROWS = 10
const FALLBACK_VIEWPORT_HEIGHT_PX = 600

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
  const isVirtualized = virtualize && rows.length > VIRTUALIZATION_THRESHOLD

  const [scrollState, setScrollState] = useState<{
    scrollTop: number
    viewportHeight: number
  }>({
    scrollTop: 0,
    viewportHeight: FALLBACK_VIEWPORT_HEIGHT_PX,
  })

  useEffect(() => {
    const container = scrollContainerRef?.current
    if (!isVirtualized || !container) {
      return undefined
    }

    const syncScroll = () => {
      setScrollState({
        scrollTop: container.scrollTop,
        viewportHeight: container.clientHeight || FALLBACK_VIEWPORT_HEIGHT_PX,
      })
    }

    syncScroll()
    container.addEventListener('scroll', syncScroll, { passive: true })
    return () => {
      container.removeEventListener('scroll', syncScroll)
    }
  }, [isVirtualized, scrollContainerRef])

  let startIndex = 0
  let endIndex = rows.length
  if (isVirtualized) {
    const maxScrollTop = Math.max(0, rows.length * rowHeight - scrollState.viewportHeight)
    const clampedScrollTop = Math.min(Math.max(0, scrollState.scrollTop), maxScrollTop)
    startIndex = Math.max(0, Math.floor(clampedScrollTop / rowHeight) - overscan)
    endIndex = Math.min(
      rows.length,
      Math.ceil((clampedScrollTop + scrollState.viewportHeight) / rowHeight) + overscan,
    )
  }

  const visibleRows = isVirtualized ? rows.slice(startIndex, endIndex) : rows
  const topSpacerHeight = isVirtualized ? startIndex * rowHeight : 0
  const bottomSpacerHeight = isVirtualized ? (rows.length - endIndex) * rowHeight : 0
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
