import type { SavedView } from '@/api/types'

export const EMPTY_EXCLUDE_LABEL = 'None'
export const ALL_TYPES_LABEL = 'All'

export interface SavedViewColumnsOptions {
  onApplyView: (view: SavedView) => void
  onRequestDeleteView: (view: SavedView) => void
}

export function SavedViewTargetBadge({
  instanceId,
  database,
}: Pick<SavedView, 'instanceId' | 'database'>) {
  return (
    <span className="inline-flex items-center whitespace-nowrap rounded bg-neutral-100 px-2 py-0.5 font-mono text-xs text-neutral-700 dark:bg-neutral-800 dark:text-neutral-300">
      {instanceId} · DB{database}
    </span>
  )
}

export function SavedViewActions({
  view,
  onApplyView,
  onRequestDeleteView,
}: SavedViewColumnsOptions & { view: SavedView }) {
  return (
    <div className="flex flex-nowrap items-center gap-2 whitespace-nowrap">
      <button
        type="button"
        onClick={() => onApplyView(view)}
        aria-label={`Open view ${view.name}`}
        className="whitespace-nowrap rounded-md bg-neutral-900 px-3 py-1 text-xs font-medium text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
      >
        Open in Key Browser
      </button>
      <button
        type="button"
        onClick={() => onRequestDeleteView(view)}
        aria-label={`Delete view ${view.name}`}
        className="whitespace-nowrap rounded-md px-2.5 py-1 text-xs font-medium text-red-600 hover:bg-red-50 dark:text-red-400 dark:hover:bg-red-950/40"
      >
        Delete
      </button>
    </div>
  )
}
