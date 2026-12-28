import type { ColumnDef } from '@tanstack/react-table'
import type { SavedView } from '@/api/types'
import { RedisTypeBadge } from '@/components/common/RedisTypeBadge'
import { dataTableFeatures } from '@/components/data-table/tableFeatures'
import {
  ALL_TYPES_LABEL,
  EMPTY_EXCLUDE_LABEL,
  SavedViewActions,
  type SavedViewColumnsOptions,
  SavedViewTargetBadge,
} from './SavedViewShared'

const DEFAULT_TYPE_SEARCH_TOKEN = 'all'

export function buildSavedViewColumns({
  onApplyView,
  onRequestDeleteView,
}: SavedViewColumnsOptions): ColumnDef<typeof dataTableFeatures, SavedView>[] {
  return [
    {
      accessorKey: 'name',
      header: 'Name',
      cell: (info) => {
        const view = info.row.original
        return (
          <button
            type="button"
            title={view.name}
            onClick={() => onApplyView(view)}
            className="block max-w-[16rem] truncate text-left font-semibold text-neutral-900 hover:text-red-600 hover:underline dark:text-neutral-100 dark:hover:text-red-400"
          >
            {view.name}
          </button>
        )
      },
    },
    {
      id: 'target',
      header: 'Target',
      cell: (info) => (
        <SavedViewTargetBadge
          instanceId={info.row.original.instanceId}
          database={info.row.original.database}
        />
      ),
    },
    {
      accessorKey: 'pattern',
      header: 'Include Pattern',
      cell: (info) => (
        <span className="whitespace-nowrap font-mono text-xs">{info.getValue<string>()}</span>
      ),
    },
    {
      accessorKey: 'excludePattern',
      header: 'Exclude Pattern',
      cell: (info) => (
        <span className="whitespace-nowrap font-mono text-xs">
          {info.getValue<string | null>() ?? EMPTY_EXCLUDE_LABEL}
        </span>
      ),
    },
    {
      accessorKey: 'type',
      header: 'Type',
      cell: (info) => {
        const typeValue = info.getValue<string | null>()
        return typeValue ? (
          <RedisTypeBadge type={typeValue} />
        ) : (
          <span className="whitespace-nowrap font-mono text-xs uppercase">{ALL_TYPES_LABEL}</span>
        )
      },
    },
    {
      id: 'actions',
      header: 'Actions',
      cell: (info) => (
        <SavedViewActions
          view={info.row.original}
          onApplyView={onApplyView}
          onRequestDeleteView={onRequestDeleteView}
        />
      ),
    },
  ]
}

export function normalizeSavedViewSearchQuery(rawQuery: string): string {
  return rawQuery.trim().toLowerCase()
}

export function matchesSavedViewSearch(view: SavedView, normalizedQuery: string): boolean {
  if (!normalizedQuery) {
    return true
  }
  return (
    view.name.toLowerCase().includes(normalizedQuery) ||
    view.instanceId.toLowerCase().includes(normalizedQuery) ||
    `db${view.database}`.includes(normalizedQuery) ||
    view.pattern.toLowerCase().includes(normalizedQuery) ||
    (view.excludePattern ?? '').toLowerCase().includes(normalizedQuery) ||
    (view.type ?? DEFAULT_TYPE_SEARCH_TOKEN).toLowerCase().includes(normalizedQuery)
  )
}
