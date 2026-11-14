import type { SavedView } from '@/api/types'
import { ALL_TYPES_LABEL, EMPTY_EXCLUDE_LABEL, type SavedViewColumnsOptions } from './savedViewColumns'

export function SavedViewTargetBadge({
  instanceId,
  database,
}: Pick<SavedView, 'instanceId' | 'database'>) {
  return (
    <span className="rounded bg-neutral-100 px-2 py-0.5 font-mono text-xs text-neutral-700 dark:bg-neutral-800 dark:text-neutral-300">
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
    <div className="flex items-center gap-2">
      <button
        type="button"
        onClick={() => onApplyView(view)}
        aria-label={`Open view ${view.name}`}
        className="rounded bg-neutral-900 px-3 py-1 text-xs font-medium text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
      >
        Open in Key Browser
      </button>
      <button
        type="button"
        onClick={() => onRequestDeleteView(view)}
        aria-label={`Delete view ${view.name}`}
        className="rounded px-2.5 py-1 text-xs font-medium text-red-600 hover:bg-red-50 dark:text-red-400 dark:hover:bg-red-950/40"
      >
        Delete
      </button>
    </div>
  )
}

export function SavedViewsGrid({
  views,
  onApplyView,
  onRequestDeleteView,
}: SavedViewColumnsOptions & { views: SavedView[] }) {
  return (
    <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
      {views.map((view) => (
        <article
          key={view.id}
          className="flex flex-col justify-between rounded-lg border bg-white p-4 shadow-xs dark:border-neutral-700 dark:bg-neutral-900"
        >
          <div>
            <div className="flex items-start justify-between gap-2">
              <h3 className="text-sm font-semibold text-neutral-900 dark:text-neutral-100">
                {view.name}
              </h3>
              <SavedViewTargetBadge instanceId={view.instanceId} database={view.database} />
            </div>
            <dl className="mt-3 space-y-1 text-xs text-neutral-600 dark:text-neutral-400">
              <div className="flex justify-between gap-2">
                <dt>Include:</dt>
                <dd className="font-mono font-medium text-neutral-900 dark:text-neutral-100">
                  {view.pattern}
                </dd>
              </div>
              <div className="flex justify-between gap-2">
                <dt>Exclude:</dt>
                <dd className="font-mono">{view.excludePattern ?? EMPTY_EXCLUDE_LABEL}</dd>
              </div>
              <div className="flex justify-between gap-2">
                <dt>Type:</dt>
                <dd className="font-mono uppercase">{view.type ?? ALL_TYPES_LABEL}</dd>
              </div>
            </dl>
          </div>

          <div className="mt-4 flex items-center justify-end border-t pt-3 dark:border-neutral-800">
            <SavedViewActions
              view={view}
              onApplyView={onApplyView}
              onRequestDeleteView={onRequestDeleteView}
            />
          </div>
        </article>
      ))}
    </div>
  )
}
