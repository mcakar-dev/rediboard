import { useState } from 'react'
import type { KeySummary } from '@/api/types'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { useKeyMutations, useStringKeyDetail } from '@/hooks/useStringKey'
import { getErrorMessage } from '@/lib/errors'
import { formatTtl } from '@/lib/formatters'
import { useUiStore } from '@/stores/uiStore'
import { KeyTtlForm } from './KeyTtlForm'
import { KeyTypeEditorSwitch } from './KeyTypeEditorSwitch'
import { useMissingKeyGuard } from './useMissingKeyGuard'

export interface KeyDetailPanelProps {
  instanceId: string
  database: number
  selectedKey: KeySummary
  readOnly: boolean
  onClose: () => void
  onDeleted: (deletedKey: string) => void
}

export function KeyDetailPanel({
  instanceId,
  database,
  selectedKey,
  readOnly,
  onClose,
  onDeleted,
}: KeyDetailPanelProps) {
  const [forceLoadedKey, setForceLoadedKey] = useState<string | null>(null)
  const [confirmDeleteOpen, setConfirmDeleteOpen] = useState(false)
  const addToast = useUiStore((state) => state.addToast)

  const isStringKey = selectedKey.type === 'string'
  const forceLoad = forceLoadedKey === selectedKey.key

  const { data, isLoading, isError, error, refetch } = useStringKeyDetail({
    instanceId,
    database,
    keyName: isStringKey ? selectedKey.key : null,
    force: forceLoad,
  })

  const { updateKey, deleteKey, bulkOperation } = useKeyMutations(instanceId, database)
  const isMissingKeyError = useMissingKeyGuard(
    isStringKey && isError,
    error,
    selectedKey.key,
    onDeleted,
  )

  if (isMissingKeyError) {
    return null
  }

  const displayedTtl = data ? data.ttl : selectedKey.ttl

  const handleSaveValue = async (newValue: string) => {
    try {
      await updateKey.mutateAsync({
        name: selectedKey.key,
        payload: { value: newValue },
      })
      addToast(`Updated key "${selectedKey.key}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to update key "${selectedKey.key}"`), 'error')
    }
  }

  const handleSetTtl = async (ttlSeconds: number) => {
    try {
      await bulkOperation.mutateAsync({
        operation: 'SET_TTL',
        keys: [selectedKey.key],
        ttl: ttlSeconds,
      })
      addToast(`Updated TTL for "${selectedKey.key}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to update TTL for "${selectedKey.key}"`), 'error')
    }
  }

  const handleRemoveTtl = async () => {
    try {
      await bulkOperation.mutateAsync({
        operation: 'REMOVE_TTL',
        keys: [selectedKey.key],
      })
      addToast(`Removed expiration from "${selectedKey.key}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to remove expiration from "${selectedKey.key}"`), 'error')
    }
  }

  const handleConfirmDelete = async () => {
    setConfirmDeleteOpen(false)
    try {
      await deleteKey.mutateAsync(selectedKey.key)
      addToast(`Deleted key "${selectedKey.key}"`, 'success')
      onDeleted(selectedKey.key)
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to delete key "${selectedKey.key}"`), 'error')
    }
  }

  return (
    <aside
      aria-label="Key detail panel"
      className="flex h-full min-h-0 flex-col gap-4 overflow-hidden rounded border border-neutral-200 bg-white p-4 dark:border-neutral-800 dark:bg-neutral-900"
    >
      <div className="flex shrink-0 items-start justify-between gap-2 border-b pb-3 dark:border-neutral-800">
        <div className="min-w-0 space-y-1">
          <div className="flex items-center gap-2">
            <span className="rounded bg-neutral-100 px-2 py-0.5 text-xs font-medium uppercase text-neutral-700 dark:bg-neutral-800 dark:text-neutral-300">
              {selectedKey.type}
            </span>
            <span className="text-xs text-neutral-500 dark:text-neutral-400">
              {`TTL: ${formatTtl(displayedTtl)}`}
            </span>
          </div>
          <h3 className="break-all font-mono text-sm font-semibold text-neutral-900 dark:text-neutral-100">
            {selectedKey.key}
          </h3>
        </div>

        <div className="flex shrink-0 items-center gap-1.5">
          {!readOnly && (
            <button
              type="button"
              onClick={() => setConfirmDeleteOpen(true)}
              className="rounded bg-red-600 px-2.5 py-1 text-xs font-medium text-white hover:bg-red-700"
            >
              Delete Key
            </button>
          )}
          <button
            type="button"
            onClick={onClose}
            aria-label="Close key detail panel"
            className="rounded border border-neutral-300 px-2.5 py-1 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Close
          </button>
        </div>
      </div>

      {!readOnly && (
        <KeyTtlForm
          key={`ttl:${selectedKey.key}`}
          keyName={selectedKey.key}
          displayedTtl={displayedTtl}
          onSetTtl={handleSetTtl}
          onRemoveTtl={handleRemoveTtl}
        />
      )}

      <KeyTypeEditorSwitch
        instanceId={instanceId}
        database={database}
        selectedKey={selectedKey}
        readOnly={readOnly}
        stringDetail={data}
        isStringLoading={isLoading}
        isStringError={isError}
        stringError={error}
        isStringSaving={updateKey.isPending}
        onRetryString={() => void refetch()}
        onSaveString={(newValue) => void handleSaveValue(newValue)}
        onLoadFullString={() => setForceLoadedKey(selectedKey.key)}
        onDeleted={onDeleted}
      />

      <ConfirmDialog
        open={confirmDeleteOpen}
        title="Delete Key"
        message={`Are you sure you want to delete "${selectedKey.key}"?`}
        confirmLabel="Delete"
        onConfirm={() => void handleConfirmDelete()}
        onCancel={() => setConfirmDeleteOpen(false)}
      />
    </aside>
  )
}
