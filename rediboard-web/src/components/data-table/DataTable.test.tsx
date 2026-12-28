import { createRef } from 'react'
import { act, fireEvent, render, screen } from '@testing-library/react'
import type { ColumnDef } from '@tanstack/react-table'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { DataTable, VIRTUALIZATION_THRESHOLD } from './DataTable'
import { dataTableFeatures } from './tableFeatures'

interface Row {
  id: string
  label: string
}

const columns: ColumnDef<typeof dataTableFeatures, Row>[] = [
  { accessorKey: 'id', header: 'ID' },
  { accessorKey: 'label', header: 'Label' },
]

describe('DataTable', () => {
  afterEach(() => {
    vi.useRealTimers()
  })
  it('givenRows_whenRendered_thenShowsColumnHeadersAndCellValues', () => {
    render(<DataTable columns={columns} data={[{ id: '1', label: 'First' }]} />)

    expect(screen.getByText('ID')).toBeInTheDocument()
    expect(screen.getByText('Label')).toBeInTheDocument()
    expect(screen.getByText('1')).toBeInTheDocument()
    expect(screen.getByText('First')).toBeInTheDocument()
  })

  it('givenEmptyRows_whenRendered_thenShowsOnlyHeaderRow', () => {
    render(<DataTable columns={columns} data={[]} />)

    expect(screen.getByText('ID')).toBeInTheDocument()
    expect(screen.queryAllByRole('row')).toHaveLength(1)
  })

  it('givenMetaOption_whenRendered_thenPassesMetaToCellRenderers', () => {
    const metaColumns: ColumnDef<typeof dataTableFeatures, Row>[] = [
      {
        accessorKey: 'label',
        header: 'Label',
        cell: (info) => {
          const prefix =
            (info.table.options.meta as { prefix?: string } | undefined)?.prefix ?? ''
          return `${prefix}${info.getValue<string>()}`
        },
      },
    ]
    render(
      <DataTable
        columns={metaColumns}
        data={[{ id: '1', label: 'Alpha' }]}
        meta={{ prefix: 'prefix:' }}
      />,
    )

    expect(screen.getByText('prefix:Alpha')).toBeInTheDocument()
  })

  it('givenLargeDatasetWithVirtualization_whenScrolled_thenWindowsRowsAndRendersSpacers', () => {
    vi.useFakeTimers()
    const rows: Row[] = Array.from({ length: VIRTUALIZATION_THRESHOLD + 150 }, (_, idx) => ({
      id: String(idx),
      label: `Row-${idx}`,
    }))
    const containerRef = createRef<HTMLDivElement>()

    const { rerender } = render(
      <div ref={containerRef} style={{ height: '400px', overflow: 'auto' }}>
        <DataTable
          columns={columns}
          data={rows}
          virtualize
          rowHeight={40}
          overscan={2}
          scrollContainerRef={containerRef}
        />
      </div>,
    )

    expect(screen.getByText('Row-0')).toBeInTheDocument()
    expect(screen.queryByText(`Row-${rows.length - 1}`)).not.toBeInTheDocument()
    expect(screen.getByTestId('table-bottom-spacer')).toBeInTheDocument()
    expect(screen.queryByTestId('table-top-spacer')).not.toBeInTheDocument()

    Object.defineProperty(containerRef.current!, 'clientHeight', {
      configurable: true,
      value: 400,
    })
    Object.defineProperty(containerRef.current!, 'scrollTop', {
      configurable: true,
      writable: true,
      value: 4_000,
    })
    fireEvent.scroll(containerRef.current!)
    act(() => {
      vi.advanceTimersByTime(20)
    })

    expect(screen.getByTestId('table-top-spacer')).toBeInTheDocument()
    expect(screen.getByTestId('table-bottom-spacer')).toBeInTheDocument()
    expect(screen.getByText('Row-100')).toBeInTheDocument()
    expect(screen.queryByText('Row-0')).not.toBeInTheDocument()

    Object.defineProperty(containerRef.current!, 'scrollTop', {
      configurable: true,
      writable: true,
      value: rows.length * 40,
    })
    fireEvent.scroll(containerRef.current!)
    act(() => {
      vi.advanceTimersByTime(20)
    })
    expect(screen.getByText(`Row-${rows.length - 1}`)).toBeInTheDocument()
    expect(screen.queryByTestId('table-bottom-spacer')).not.toBeInTheDocument()

    rerender(<DataTable columns={columns} data={rows} virtualize />)
    expect(screen.getByText('Row-0')).toBeInTheDocument()
  })

  it('givenGetRowClassName_whenRendered_thenAppliesCustomClassToMatchingRows', () => {
    render(
      <DataTable
        columns={columns}
        data={[
          { id: '1', label: 'Active' },
          { id: '2', label: 'Inactive' },
        ]}
        getRowClassName={(row) => (row.id === '1' ? 'bg-red-50' : '')}
      />,
    )

    expect(screen.getByText('Active').closest('tr')).toHaveClass('bg-red-50')
    expect(screen.getByText('Inactive').closest('tr')).not.toHaveClass('bg-red-50')
  })
})
