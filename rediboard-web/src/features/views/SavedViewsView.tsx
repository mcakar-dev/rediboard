import { useCallback, useMemo, useState } from 'react'
import { Bookmark, LayoutGrid, List, RefreshCw, Search } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import type { SavedView } from '@/api/types'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { EmptyState } from '@/components/common/EmptyState'
import { LoadingState } from '@/components/common/LoadingState'
import { DataTable } from '@/components/data-table/DataTable'
import { useSavedViewMutations, useSavedViews } from '@/hooks/useSavedViews'
import { getErrorMessage } from '@/lib/errors'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { SavedViewsGrid } from './SavedViewsGrid'
import {
  buildSavedViewColumns,
  matchesSavedViewSearch,
  normalizeSavedViewSearchQuery,
} from './savedViewColumns'

export type SavedViewsLayoutMode = 'list' | 'grid'

function buildSavedViewTargetUrl(view: SavedView): string {
  const searchParams = new URLSearchParams()
  searchParams.set('pattern', view.pattern)
  if (view.excludePattern) {
    searchParams.set('excludePattern', view.excludePattern)
  }
  if (view.type) {
    searchParams.set('type', view.type)
  }
  const encodedInstance = encodeURIComponent(view.instanceId)
  return `/instances/${encodedInstance}/databases/${view.database}/keys?${searchParams.toString()}`
}

export function SavedViewsView() {
  const navigate = useNavigate()
  const setActiveInstanceId = useInstanceStore((state) => state.setActiveInstanceId)
  const setActiveDatabase = useInstanceStore((state) => state.setActiveDatabase)
  const addToast = useUiStore((state) => state.addToast)
  const { data: views, isLoading, isError, refetch } = useSavedViews()
  const { deleteView } = useSavedViewMutations()
  const [viewToDelete, setViewToDelete] = useState<SavedView | null>(null)
  const [searchQuery, setSearchQuery] = useState('')
  const [layoutMode, setLayoutMode] = useState<SavedViewsLayoutMode>('list')

  const handleApplyView = useCallback(
    (view: SavedView) => {
      setActiveInstanceId(view.instanceId)
      setActiveDatabase(view.database)
      navigate(buildSavedViewTargetUrl(view))
    },
    [setActiveInstanceId, setActiveDatabase, navigate],
  )

  const columns = useMemo(
    () =>
      buildSavedViewColumns({
        onApplyView: handleApplyView,
        onRequestDeleteView: setViewToDelete,
      }),
    [handleApplyView],
  )

  const filteredViews = useMemo(() => {
    const normalizedQuery = normalizeSavedViewSearchQuery(searchQuery)
    return (views ?? []).filter((view) => matchesSavedViewSearch(view, normalizedQuery))
  }, [views, searchQuery])

  const handleConfirmDelete = async () => {
    const target = viewToDelete as SavedView
    setViewToDelete(null)
    try {
      await deleteView.mutateAsync(target.id)
      addToast(`Deleted saved view "${target.name}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to delete saved view "${target.name}"`), 'error')
    }
  }

  if (isLoading) {
    return <LoadingState message="Loading saved views…" />
  }

  if (isError) {
    return (
      <div
        role="alert"
        className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700 dark:border-red-800 dark:bg-red-950/40 dark:text-red-300"
      >
        <p>Failed to load saved views.</p>
        <button
          type="button"
          onClick={() => void refetch()}
          className="mt-2 rounded-md bg-red-600 px-3 py-1 text-xs font-medium text-white hover:bg-red-700"
        >
          Retry
        </button>
      </div>
    )
  }

  return (
    <div className="min-h-0 flex-1 space-y-4 overflow-y-auto pr-1">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-bold text-neutral-900 dark:text-neutral-100">Saved Views</h2>
          <p className="text-xs text-neutral-500 dark:text-neutral-400">
            Persisted filter presets across Redis instances and databases
          </p>
        </div>
        <button
          type="button"
          onClick={() => void refetch()}
          className="inline-flex items-center gap-1.5 rounded-md border border-neutral-300 bg-white px-3 py-1.5 text-xs font-medium hover:bg-neutral-50 dark:border-neutral-700 dark:bg-neutral-900 dark:hover:bg-neutral-800"
        >
          <RefreshCw aria-hidden="true" className="h-3.5 w-3.5" />
          Refresh Views
        </button>
      </div>

      {!views || views.length === 0 ? (
        <EmptyState
          icon={<Bookmark className="h-5 w-5" />}
          title="No saved views yet"
          description='Use the "Save View" button in the Key Browser to save your favorite filter presets.'
        />
      ) : (
        <>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="relative">
              <Search
                aria-hidden="true"
                className="pointer-events-none absolute top-1/2 left-2.5 h-3.5 w-3.5 -translate-y-1/2 text-neutral-400"
              />
              <input
                type="search"
                aria-label="Search saved views"
                value={searchQuery}
                onChange={(event) => setSearchQuery(event.target.value)}
                placeholder="Search by name, instance, pattern, or type…"
                className="w-80 max-w-full rounded-md border border-neutral-300 bg-white py-1.5 pr-3 pl-8 text-xs text-neutral-900 dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-100"
              />
            </div>
            <div className="flex items-center gap-3">
              <span className="text-xs text-neutral-500 dark:text-neutral-400">
                {`Showing ${filteredViews.length} of ${views.length} views`}
              </span>
              <div
                className="inline-flex overflow-hidden rounded-md border border-neutral-300 bg-white dark:border-neutral-700 dark:bg-neutral-900"
                role="group"
                aria-label="Saved views layout"
              >
                <button
                  type="button"
                  aria-pressed={layoutMode === 'list'}
                  onClick={() => setLayoutMode('list')}
                  className={`inline-flex items-center gap-1 px-2.5 py-1.5 text-xs font-medium ${
                    layoutMode === 'list'
                      ? 'bg-neutral-900 text-white dark:bg-neutral-100 dark:text-neutral-900'
                      : 'text-neutral-700 hover:bg-neutral-100 dark:text-neutral-300 dark:hover:bg-neutral-800'
                  }`}
                >
                  <List aria-hidden="true" className="h-3.5 w-3.5" />
                  List View
                </button>
                <button
                  type="button"
                  aria-pressed={layoutMode === 'grid'}
                  onClick={() => setLayoutMode('grid')}
                  className={`inline-flex items-center gap-1 px-2.5 py-1.5 text-xs font-medium ${
                    layoutMode === 'grid'
                      ? 'bg-neutral-900 text-white dark:bg-neutral-100 dark:text-neutral-900'
                      : 'text-neutral-700 hover:bg-neutral-100 dark:text-neutral-300 dark:hover:bg-neutral-800'
                  }`}
                >
                  <LayoutGrid aria-hidden="true" className="h-3.5 w-3.5" />
                  Grid View
                </button>
              </div>
            </div>
          </div>

          {filteredViews.length === 0 ? (
            <EmptyState title="No saved views match your search." />
          ) : layoutMode === 'list' ? (
            <div className="overflow-auto rounded-lg border border-neutral-200 bg-white dark:border-neutral-800 dark:bg-neutral-900">
              <DataTable columns={columns} data={filteredViews} />
            </div>
          ) : (
            <SavedViewsGrid
              views={filteredViews}
              onApplyView={handleApplyView}
              onRequestDeleteView={setViewToDelete}
            />
          )}
        </>
      )}

      <ConfirmDialog
        open={Boolean(viewToDelete)}
        title="Delete Saved View"
        message={`Are you sure you want to delete saved view "${viewToDelete?.name ?? ''}"?`}
        confirmLabel="Delete"
        onConfirm={() => void handleConfirmDelete()}
        onCancel={() => setViewToDelete(null)}
      />
    </div>
  )
}
