import type { SavedView } from '@/api/types'
import { RedisTypeBadge } from '@/components/common/RedisTypeBadge'
import {
  ALL_TYPES_LABEL,
  EMPTY_EXCLUDE_LABEL,
  SavedViewActions,
  type SavedViewColumnsOptions,
  SavedViewTargetBadge,
} from './SavedViewShared'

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
                <button
                  type="button"
                  onClick={() => onApplyView(view)}
                  className="text-left hover:text-red-600 hover:underline dark:hover:text-red-400"
                >
                  {view.name}
                </button>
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
                <dd>
                  {view.type ? (
                    <RedisTypeBadge type={view.type} />
                  ) : (
                    <span className="font-mono uppercase">{ALL_TYPES_LABEL}</span>
                  )}
                </dd>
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
