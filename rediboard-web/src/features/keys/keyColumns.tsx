import type { ColumnDef } from '@tanstack/react-table'
import type { KeySummary } from '@/api/types'
import { dataTableFeatures } from '@/components/data-table/tableFeatures'
import { formatTtl } from './namespaceTree'

export const keyColumns: ColumnDef<typeof dataTableFeatures, KeySummary>[] = [
  {
    accessorKey: 'key',
    header: 'Key',
    cell: (info) => (
      <span className="font-mono text-xs text-neutral-900 dark:text-neutral-100">
        {info.getValue<string>()}
      </span>
    ),
  },
  {
    accessorKey: 'type',
    header: 'Type',
    cell: (info) => (
      <span className="inline-block rounded bg-neutral-100 px-2 py-0.5 text-xs font-medium uppercase text-neutral-700 dark:bg-neutral-800 dark:text-neutral-300">
        {info.getValue<string>()}
      </span>
    ),
  },
  {
    accessorKey: 'ttl',
    header: 'TTL',
    cell: (info) => formatTtl(info.getValue<number>()),
  },
]
