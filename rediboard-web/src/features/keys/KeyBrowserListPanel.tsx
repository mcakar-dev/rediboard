import { useRef } from 'react'
import type { ColumnDef } from '@tanstack/react-table'
import type { KeySummary } from '@/api/types'
import { DataTable } from '@/components/data-table/DataTable'
import { dataTableFeatures } from '@/components/data-table/tableFeatures'
import type { KeyViewMode } from './KeyBrowserToolbar'
import { KeyTreeView } from './KeyTreeView'

export interface KeyBrowserListPanelProps {
  keys: KeySummary[]
  columns: ColumnDef<typeof dataTableFeatures, KeySummary>[]
  tableMeta?: Record<string, unknown>
  viewMode: KeyViewMode
  hasMore: boolean
  isLoading: boolean
  isFetchingNextPage: boolean
  isError: boolean
  onRetry: () => void
  onLoadMore: () => void
  onSelectKey: (item: KeySummary) => void
}

export function KeyBrowserListPanel({
  keys,
  columns,
  tableMeta,
  viewMode,
  hasMore,
  isLoading,
  isFetchingNextPage,
  isError,
  onRetry,
  onLoadMore,
  onSelectKey,
}: KeyBrowserListPanelProps) {
  const scrollContainerRef = useRef<HTMLDivElement>(null)

  return (
    <div
      ref={scrollContainerRef}
      aria-label="Key list panel"
      className="min-h-0 flex-1 space-y-2 overflow-y-auto pr-1"
    >
      {isLoading && <p>Scanning keys…</p>}
      {isError && (
        <div role="alert" className="space-y-3">
          <p>Failed to scan keys.</p>
          <button
            type="button"
            onClick={onRetry}
            className="rounded bg-neutral-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Retry
          </button>
        </div>
      )}
      {!isLoading && !isError && (
        <>
          {keys.length === 0 ? (
            <p className={hasMore ? 'text-xs text-neutral-500 dark:text-neutral-400' : undefined}>
              {hasMore
                ? 'No matching keys found in this scan batch. More keys remain in the database.'
                : 'No keys found matching the current filter.'}
            </p>
          ) : viewMode === 'flat' ? (
            <DataTable
              columns={columns}
              data={keys}
              meta={tableMeta}
              virtualize
              scrollContainerRef={scrollContainerRef}
            />
          ) : (
            <KeyTreeView
              keys={keys}
              scrollContainerRef={scrollContainerRef}
              onSelectKey={onSelectKey}
            />
          )}
          {hasMore && (
            <div className="flex justify-center pt-2">
              <button
                type="button"
                disabled={isFetchingNextPage}
                onClick={onLoadMore}
                className="rounded border border-neutral-300 px-4 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 disabled:cursor-not-allowed disabled:opacity-60 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
              >
                {isFetchingNextPage ? 'Loading more…' : 'Load More'}
              </button>
            </div>
          )}
        </>
      )}
    </div>
  )
}
