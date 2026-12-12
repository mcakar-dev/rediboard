import type { ColumnDef } from '@tanstack/react-table'
import type { KeySummary } from '@/api/types'
import { dataTableFeatures } from '@/components/data-table/tableFeatures'
import { formatTtl } from '@/lib/formatters'

export interface KeyColumnsOptions {
  onToggleSelectKey: (key: string) => void
  onSelectKeyDetail: (item: KeySummary) => void
  readOnly: boolean
}

export interface KeyTableMeta {
  selectedKeys?: Set<string>
}

export function buildKeyColumns({
  onToggleSelectKey,
  onSelectKeyDetail,
  readOnly,
}: KeyColumnsOptions): ColumnDef<typeof dataTableFeatures, KeySummary>[] {
  const columns: ColumnDef<typeof dataTableFeatures, KeySummary>[] = []

  if (!readOnly) {
    columns.push({
      id: 'select',
      header: 'Select',
      cell: (info) => {
        const keyName = info.row.original.key
        const meta = info.table.options.meta as KeyTableMeta | undefined
        const isChecked = meta?.selectedKeys?.has(keyName) ?? false
        return (
          <input
            type="checkbox"
            aria-label={`Select key ${keyName}`}
            checked={isChecked}
            onChange={() => onToggleSelectKey(keyName)}
          />
        )
      },
    })
  }

  columns.push(
    {
      accessorKey: 'key',
      header: 'Key',
      cell: (info) => {
        const item = info.row.original
        return (
          <button
            type="button"
            onClick={() => onSelectKeyDetail(item)}
            className="text-left font-mono text-xs text-neutral-900 hover:underline dark:text-neutral-100"
          >
            {info.getValue<string>()}
          </button>
        )
      },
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
  )

  return columns
}
