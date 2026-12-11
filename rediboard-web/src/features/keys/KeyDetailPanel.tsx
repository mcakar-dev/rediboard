import { useEffect, useState } from 'react'
import type { KeySummary } from '@/api/types'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { StringEditor } from '@/components/key-editor/StringEditor'
import { useKeyMutations, useStringKeyDetail } from '@/hooks/useStringKey'
import { getErrorMessage, isNotFoundError } from '@/lib/errors'
import { useUiStore } from '@/stores/uiStore'
import { HashKeyDetailSection, SetKeyDetailSection } from './CollectionKeyEditors'
import { KeyDetailErrorAlert } from './KeyDetailErrorAlert'
import { KeyTtlForm } from './KeyTtlForm'
import { ListKeyDetailSection, ZSetKeyDetailSection } from './OrderedKeyEditors'
import { StreamKeyDetailSection } from './StreamKeyEditor'
import { formatTtl } from './namespaceTree'

export interface KeyDetailPanelProps {
  instanceId: string
  database: number
  selectedKey: KeySummary
  readOnly: boolean
  onClose: () => void
  onDeleted: (deletedKey: string) => void
}

const SUPPORTED_EDITOR_TYPES = new Set(['string', 'hash', 'set', 'list', 'zset', 'stream'])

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
  const isHashKey = selectedKey.type === 'hash'
  const isSetKey = selectedKey.type === 'set'
  const isListKey = selectedKey.type === 'list'
  const isZSetKey = selectedKey.type === 'zset'
  const isStreamKey = selectedKey.type === 'stream'
  const isSupportedType = SUPPORTED_EDITOR_TYPES.has(selectedKey.type)
  const forceLoad = forceLoadedKey === selectedKey.key

  const { data, isLoading, isError, error, refetch } = useStringKeyDetail({
    instanceId,
    database,
    keyName: isStringKey ? selectedKey.key : null,
    force: forceLoad,
  })

  const { updateKey, deleteKey, bulkOperation } = useKeyMutations(instanceId, database)
  const isMissingKeyError = isStringKey && isError && isNotFoundError(error)

  useEffect(() => {
    if (isMissingKeyError) {
      addToast(`Key "${selectedKey.key}" no longer exists`, 'error')
      onDeleted(selectedKey.key)
    }
  }, [isMissingKeyError, selectedKey.key, addToast, onDeleted])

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

      {!isSupportedType && (
        <p className="text-xs text-neutral-500 dark:text-neutral-400">
          {`Editing '${selectedKey.type}' keys is not currently supported.`}
        </p>
      )}

      {isStringKey && isLoading && <p className="text-xs">Loading key value…</p>}

      {isStringKey && isError && (
        <KeyDetailErrorAlert
          message={getErrorMessage(error, `Failed to load key "${selectedKey.key}".`)}
          onRetry={() => void refetch()}
        />
      )}

      {isStringKey && !isError && data && (
        <StringEditor
          key={`editor:${data.key}`}
          keyName={data.key}
          value={data.value}
          valueTruncated={data.valueTruncated}
          sizeBytes={data.size}
          memoryUsageBytes={data.memoryUsageBytes}
          readOnly={readOnly}
          isSaving={updateKey.isPending}
          onSave={(newValue) => void handleSaveValue(newValue)}
          onLoadFullValue={() => setForceLoadedKey(selectedKey.key)}
        />
      )}

      {isHashKey && (
        <HashKeyDetailSection
          key={`editor:${selectedKey.key}`}
          instanceId={instanceId}
          database={database}
          keyName={selectedKey.key}
          readOnly={readOnly}
          onMissingOrError={onDeleted}
        />
      )}

      {isSetKey && (
        <SetKeyDetailSection
          key={`editor:${selectedKey.key}`}
          instanceId={instanceId}
          database={database}
          keyName={selectedKey.key}
          readOnly={readOnly}
          onMissingOrError={onDeleted}
        />
      )}

      {isListKey && (
        <ListKeyDetailSection
          key={`editor:${selectedKey.key}`}
          instanceId={instanceId}
          database={database}
          keyName={selectedKey.key}
          readOnly={readOnly}
          onMissingOrError={onDeleted}
        />
      )}

      {isZSetKey && (
        <ZSetKeyDetailSection
          key={`editor:${selectedKey.key}`}
          instanceId={instanceId}
          database={database}
          keyName={selectedKey.key}
          readOnly={readOnly}
          onMissingOrError={onDeleted}
        />
      )}

      {isStreamKey && (
        <StreamKeyDetailSection
          key={`editor:${selectedKey.key}`}
          instanceId={instanceId}
          database={database}
          keyName={selectedKey.key}
          readOnly={readOnly}
          onMissingOrError={onDeleted}
        />
      )}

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
