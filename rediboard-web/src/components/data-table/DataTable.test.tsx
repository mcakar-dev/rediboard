import { render, screen } from '@testing-library/react'
import type { ColumnDef } from '@tanstack/react-table'
import { describe, expect, it } from 'vitest'
import { DataTable } from './DataTable'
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
})
