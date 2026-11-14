import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import type { SavedView } from '@/api/types'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { useSavedViewMutations, useSavedViews } from '@/hooks/useSavedViews'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'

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
  const { setActiveInstanceId, setActiveDatabase } = useInstanceStore()
  const addToast = useUiStore((state) => state.addToast)
  const { data: views, isLoading, isError, refetch } = useSavedViews()
  const { deleteView } = useSavedViewMutations()
  const [viewToDelete, setViewToDelete] = useState<SavedView | null>(null)

  const handleApplyView = (view: SavedView) => {
    setActiveInstanceId(view.instanceId)
    setActiveDatabase(view.database)
    navigate(buildSavedViewTargetUrl(view))
  }

  const handleConfirmDelete = async () => {
    const target = viewToDelete as SavedView
    setViewToDelete(null)
    try {
      await deleteView.mutateAsync(target.id)
      addToast(`Deleted saved view "${target.name}"`, 'success')
    } catch {
      addToast(`Failed to delete saved view "${target.name}"`, 'error')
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
    <div className="space-y-4">
      <div className="flex items-center justify-between">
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
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
          {views.map((view) => (
            <div
              key={view.id}
              className="flex flex-col justify-between rounded-lg border bg-white p-4 shadow-xs dark:border-neutral-700 dark:bg-neutral-900"
            >
              <div>
                <div className="flex items-start justify-between gap-2">
                  <h3 className="text-sm font-semibold text-neutral-900 dark:text-neutral-100">
                    {view.name}
                  </h3>
                  <span className="rounded bg-neutral-100 px-2 py-0.5 font-mono text-xs text-neutral-700 dark:bg-neutral-800 dark:text-neutral-300">
                    {view.instanceId} · DB{view.database}
                  </span>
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
                    <dd className="font-mono">
                      {view.excludePattern ?? 'None'}
                    </dd>
                  </div>
                  <div className="flex justify-between gap-2">
                    <dt>Type:</dt>
                    <dd className="font-mono uppercase">
                      {view.type ?? 'All'}
                    </dd>
                  </div>
                </dl>
              </div>

              <div className="mt-4 flex items-center justify-end gap-2 border-t pt-3 dark:border-neutral-800">
                <button
                  type="button"
                  onClick={() => setViewToDelete(view)}
                  aria-label={`Delete view ${view.name}`}
                  className="rounded px-2.5 py-1 text-xs font-medium text-red-600 hover:bg-red-50 dark:text-red-400 dark:hover:bg-red-950/40"
                >
                  Delete
                </button>
                <button
                  type="button"
                  onClick={() => handleApplyView(view)}
                  aria-label={`Open view ${view.name}`}
                  className="rounded bg-neutral-900 px-3 py-1 text-xs font-medium text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
                >
                  Open in Key Browser
                </button>
              </div>
            </div>
          ))}
        </div>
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
