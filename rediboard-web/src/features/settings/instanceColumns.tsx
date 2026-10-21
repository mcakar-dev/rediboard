import type { ColumnDef } from '@tanstack/react-table'
import { StatusBadge } from '@/components/common/StatusBadge'
import { dataTableFeatures } from '@/components/data-table/tableFeatures'
import type { InstanceSummary } from '@/api/types'
import { TestConnectionButton } from './TestConnectionButton'

export function createInstanceColumns(
  onTestConnection: (instance: InstanceSummary) => Promise<void> | void,
): ColumnDef<typeof dataTableFeatures, InstanceSummary>[] {
  return [
    {
      accessorKey: 'name',
      header: 'Name',
    },
    {
      accessorKey: 'host',
      header: 'Host',
    },
    {
      accessorKey: 'port',
      header: 'Port',
    },
    {
      accessorKey: 'mode',
      header: 'Mode',
    },
    {
      accessorKey: 'readOnly',
      header: 'Read-Only',
      cell: (info) => (info.getValue() ? 'Yes' : 'No'),
    },
    {
      accessorKey: 'status',
      header: 'Status',
      cell: (info) => <StatusBadge status={info.getValue<InstanceSummary['status']>()} />,
    },
    {
      id: 'actions',
      header: 'Actions',
      cell: (info) => (
        <TestConnectionButton
          instance={info.row.original}
          onTestConnection={onTestConnection}
        />
      ),
    },
  ]
}
