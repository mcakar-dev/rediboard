import { useCallback, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import type { SavedView } from '@/api/types'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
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
    return <p className="p-4 text-sm text-neutral-500">Loading saved views…</p>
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
          className="mt-2 rounded bg-red-600 px-3 py-1 text-xs font-medium text-white hover:bg-red-700"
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
          className="rounded border border-neutral-300 px-3 py-1.5 text-xs font-medium hover:bg-neutral-100 dark:border-neutral-700 dark:hover:bg-neutral-800"
        >
          Refresh Views
        </button>
      </div>

      {!views || views.length === 0 ? (
        <div className="rounded-lg border bg-white p-8 text-center dark:border-neutral-700 dark:bg-neutral-900">
          <p className="text-sm font-medium text-neutral-900 dark:text-neutral-100">
            No saved views yet
          </p>
          <p className="mt-1 text-xs text-neutral-500 dark:text-neutral-400">
            Use the &ldquo;Save View&rdquo; button in the Key Browser to save your favorite filter presets.
          </p>
        </div>
      ) : (
        <>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <input
              type="search"
              aria-label="Search saved views"
              value={searchQuery}
              onChange={(event) => setSearchQuery(event.target.value)}
              placeholder="Search by name, instance, pattern, or type…"
              className="w-72 rounded border border-neutral-300 bg-white px-3 py-1.5 text-xs text-neutral-900 dark:border-neutral-700 dark:bg-neutral-800 dark:text-neutral-100"
            />
            <div className="flex items-center gap-3">
              <span className="text-xs text-neutral-500 dark:text-neutral-400">
                {`Showing ${filteredViews.length} of ${views.length} views`}
              </span>
              <div
                className="inline-flex rounded border border-neutral-300 dark:border-neutral-700"
                role="group"
                aria-label="Saved views layout"
              >
                <button
                  type="button"
                  aria-pressed={layoutMode === 'list'}
                  onClick={() => setLayoutMode('list')}
                  className={`px-2.5 py-1 text-xs font-medium ${
                    layoutMode === 'list'
                      ? 'bg-neutral-900 text-white dark:bg-neutral-100 dark:text-neutral-900'
                      : 'text-neutral-700 hover:bg-neutral-100 dark:text-neutral-300 dark:hover:bg-neutral-800'
                  }`}
                >
                  List View
                </button>
                <button
                  type="button"
                  aria-pressed={layoutMode === 'grid'}
                  onClick={() => setLayoutMode('grid')}
                  className={`px-2.5 py-1 text-xs font-medium ${
                    layoutMode === 'grid'
                      ? 'bg-neutral-900 text-white dark:bg-neutral-100 dark:text-neutral-900'
                      : 'text-neutral-700 hover:bg-neutral-100 dark:text-neutral-300 dark:hover:bg-neutral-800'
                  }`}
                >
                  Grid View
                </button>
              </div>
            </div>
          </div>

          {filteredViews.length === 0 ? (
            <p className="rounded-lg border bg-white p-6 text-center text-sm text-neutral-500 dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-400">
              No saved views match your search.
            </p>
          ) : layoutMode === 'list' ? (
            <DataTable columns={columns} data={filteredViews} />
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
