import type { ColumnDef } from '@tanstack/react-table'
import type { KeySummary } from '@/api/types'
import { RedisTypeBadge } from '@/components/common/RedisTypeBadge'
import { dataTableFeatures } from '@/components/data-table/tableFeatures'
import { formatTtl } from '@/lib/formatters'

export interface KeyColumnsOptions {
  onToggleSelectKey: (key: string) => void
  onSelectKeyDetail: (item: KeySummary) => void
  readOnly: boolean
}

export interface KeyTableMeta {
  selectedKeys?: Set<string>
  allVisibleSelected?: boolean
  hasVisibleKeys?: boolean
  onToggleSelectAll?: () => void
  isCompact?: boolean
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
      header: (info) => {
        const meta = info.table.options.meta as KeyTableMeta | undefined
        return (
          <input
            type="checkbox"
            aria-label="Select all visible keys"
            disabled={!meta?.hasVisibleKeys}
            checked={Boolean(meta?.allVisibleSelected)}
            onChange={() => meta?.onToggleSelectAll?.()}
            className="rounded border-neutral-300 text-red-600 focus:ring-red-500 dark:border-neutral-600"
          />
        )
      },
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
            className="rounded border-neutral-300 text-red-600 focus:ring-red-500 dark:border-neutral-600"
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
        const meta = info.table.options.meta as KeyTableMeta | undefined
        const keyClassName = meta?.isCompact
          ? 'block max-w-[7.5rem] truncate text-left font-mono text-xs text-neutral-900 hover:text-red-600 hover:underline xl:max-w-[12rem] dark:text-neutral-100 dark:hover:text-red-400'
          : 'text-left font-mono text-xs text-neutral-900 hover:text-red-600 hover:underline dark:text-neutral-100 dark:hover:text-red-400'
        return (
          <button
            type="button"
            title={meta?.isCompact ? item.key : undefined}
            onClick={() => onSelectKeyDetail(item)}
            className={keyClassName}
          >
            {info.getValue<string>()}
          </button>
        )
      },
    },
    {
      accessorKey: 'type',
      header: 'Type',
      cell: (info) => <RedisTypeBadge type={info.getValue<string>()} />,
    },
    {
      accessorKey: 'ttl',
      header: 'TTL',
      cell: (info) => (
        <span className="whitespace-nowrap font-mono text-xs text-neutral-600 dark:text-neutral-400">
          {formatTtl(info.getValue<number>())}
        </span>
      ),
    },
  )

  return columns
}
