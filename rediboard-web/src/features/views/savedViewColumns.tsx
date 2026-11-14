import type { ColumnDef } from '@tanstack/react-table'
import type { SavedView } from '@/api/types'
import { dataTableFeatures } from '@/components/data-table/tableFeatures'
import { SavedViewActions, SavedViewTargetBadge } from './SavedViewsGrid'

export const EMPTY_EXCLUDE_LABEL = 'None'
export const ALL_TYPES_LABEL = 'All'
const DEFAULT_TYPE_SEARCH_TOKEN = 'all'

export interface SavedViewColumnsOptions {
  onApplyView: (view: SavedView) => void
  onRequestDeleteView: (view: SavedView) => void
}

export function buildSavedViewColumns({
  onApplyView,
  onRequestDeleteView,
}: SavedViewColumnsOptions): ColumnDef<typeof dataTableFeatures, SavedView>[] {
  return [
    {
      accessorKey: 'name',
      header: 'Name',
      cell: (info) => (
        <span className="font-semibold text-neutral-900 dark:text-neutral-100">
          {info.getValue<string>()}
        </span>
      ),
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
      cell: (info) => <span className="font-mono">{info.getValue<string>()}</span>,
    },
    {
      accessorKey: 'excludePattern',
      header: 'Exclude Pattern',
      cell: (info) => (
        <span className="font-mono">{info.getValue<string | null>() ?? EMPTY_EXCLUDE_LABEL}</span>
      ),
    },
    {
      accessorKey: 'type',
      header: 'Type',
      cell: (info) => (
        <span className="font-mono uppercase">{info.getValue<string | null>() ?? ALL_TYPES_LABEL}</span>
      ),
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
