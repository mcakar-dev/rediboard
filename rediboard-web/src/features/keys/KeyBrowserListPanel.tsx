import { useCallback, useRef } from 'react'
import type { ColumnDef } from '@tanstack/react-table'
import { KeyRound } from 'lucide-react'
import type { KeySummary } from '@/api/types'
import { EmptyState } from '@/components/common/EmptyState'
import { LoadingState } from '@/components/common/LoadingState'
import { DataTable } from '@/components/data-table/DataTable'
import { dataTableFeatures } from '@/components/data-table/tableFeatures'
import type { KeyViewMode } from './KeyBrowserToolbar'
import { KeyTreeView } from './KeyTreeView'

export interface KeyBrowserListPanelProps {
  keys: KeySummary[]
  columns: ColumnDef<typeof dataTableFeatures, KeySummary>[]
  tableMeta?: Record<string, unknown>
  activeKeyName?: string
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
  activeKeyName,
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
  const getRowClassName = useCallback(
    (row: KeySummary) =>
      row.key === activeKeyName
        ? 'bg-red-50/60 hover:bg-red-50/80 dark:bg-red-950/30 dark:hover:bg-red-950/40'
        : '',
    [activeKeyName],
  )

  return (
    <div
      ref={scrollContainerRef}
      aria-label="Key list panel"
      className="min-h-0 flex-1 space-y-2 overflow-y-auto rounded-lg border border-neutral-200 bg-white dark:border-neutral-800 dark:bg-neutral-900"
    >
      {isLoading && <LoadingState message="Scanning keys…" />}
      {isError && (
        <div role="alert" className="space-y-3 p-4">
          <p className="text-sm text-red-600 dark:text-red-400">Failed to scan keys.</p>
          <button
            type="button"
            onClick={onRetry}
            className="rounded-md bg-red-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-red-700"
          >
            Retry
          </button>
        </div>
      )}
      {!isLoading && !isError && (
        <>
          {keys.length === 0 ? (
            <div className="p-4">
              <EmptyState
                icon={<KeyRound className="h-5 w-5" />}
                title={
                  hasMore
                    ? 'No matching keys found in this scan batch. More keys remain in the database.'
                    : 'No keys found matching the current filter.'
                }
              />
            </div>
          ) : viewMode === 'flat' ? (
            <DataTable
              columns={columns}
              data={keys}
              meta={tableMeta}
              virtualize
              scrollContainerRef={scrollContainerRef}
              getRowClassName={getRowClassName}
            />
          ) : (
            <div className="p-2">
              <KeyTreeView
                keys={keys}
                activeKeyName={activeKeyName}
                scrollContainerRef={scrollContainerRef}
                onSelectKey={onSelectKey}
              />
            </div>
          )}
          {hasMore && (
            <div className="flex justify-center p-2">
              <button
                type="button"
                disabled={isFetchingNextPage}
                onClick={onLoadMore}
                className="rounded-md border border-neutral-300 bg-white px-4 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 disabled:cursor-not-allowed disabled:opacity-60 dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-300 dark:hover:bg-neutral-800"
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
