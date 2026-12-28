import { useCallback, useState } from 'react'
import type { KeySummary, RedisDataType } from '@/api/types'
import { useSavedViewMutations } from '@/hooks/useSavedViews'
import { useKeyMutations } from '@/hooks/useStringKey'
import { getErrorMessage } from '@/lib/errors'
import { useUiStore } from '@/stores/uiStore'
import type { KeyExportFormat } from './KeyBrowserToolbar'
import { prepareKeyExport, triggerFileDownload } from './keyExport'

export interface UseKeyBrowserActionsOptions {
  instanceId: string
  database: number
  pattern: string
  excludePattern?: string
  selectedType?: RedisDataType
  keys: KeySummary[]
  onPinCreatedKey: (summary: KeySummary) => void
  onClearIfSelectedInSet: (deletedKeys: Set<string>) => void
}

export function useKeyBrowserActions({
  instanceId,
  database,
  pattern,
  excludePattern,
  selectedType,
  keys,
  onPinCreatedKey,
  onClearIfSelectedInSet,
}: UseKeyBrowserActionsOptions) {
  const addToast = useUiStore((state) => state.addToast)
  const [selectedKeySet, setSelectedKeySet] = useState<Set<string>>(() => new Set())
  const [createModalOpen, setCreateModalOpen] = useState(false)
  const [saveViewModalOpen, setSaveViewModalOpen] = useState(false)
  const [confirmBulkDeleteOpen, setConfirmBulkDeleteOpen] = useState(false)

  const { createKey, bulkOperation } = useKeyMutations(instanceId, database)
  const { createView } = useSavedViewMutations()

  const toggleSelectKey = useCallback((keyName: string) => {
    setSelectedKeySet((previous) => {
      const next = new Set(previous)
      if (next.has(keyName)) next.delete(keyName)
      else next.add(keyName)
      return next
    })
  }, [])

  const toggleSelectAllVisible = useCallback(() => {
    setSelectedKeySet((previous) => {
      const allSelected = keys.length > 0 && keys.every((item) => previous.has(item.key))
      if (allSelected) {
        return new Set()
      }
      return new Set(keys.map((item) => item.key))
    })
  }, [keys])

  const removeSelectedKeys = useCallback((deletedKeys: Set<string>) => {
    setSelectedKeySet((previous) => {
      const next = new Set(previous)
      for (const key of deletedKeys) {
        next.delete(key)
      }
      return next
    })
  }, [])

  const openCreateModal = useCallback(() => setCreateModalOpen(true), [])
  const closeCreateModal = useCallback(() => setCreateModalOpen(false), [])
  const openSaveViewModal = useCallback(() => setSaveViewModalOpen(true), [])
  const closeSaveViewModal = useCallback(() => setSaveViewModalOpen(false), [])
  const openBulkDeleteModal = useCallback(() => setConfirmBulkDeleteOpen(true), [])
  const closeBulkDeleteModal = useCallback(() => setConfirmBulkDeleteOpen(false), [])

  const handleCreateKey = useCallback(
    (payload: { key: string; value: string; ttl?: number }) => {
      void (async () => {
        try {
          const created = await createKey.mutateAsync({ ...payload, type: 'string' })
          setCreateModalOpen(false)
          onPinCreatedKey({ key: created.key, type: created.type, ttl: created.ttl })
          addToast(`Created key "${created.key}"`, 'success')
        } catch (err) {
          addToast(getErrorMessage(err, `Failed to create key "${payload.key}"`), 'error')
        }
      })()
    },
    [createKey, onPinCreatedKey, addToast],
  )

  const handleSaveView = useCallback(
    (viewName: string) => {
      void (async () => {
        try {
          const saved = await createView.mutateAsync({
            name: viewName,
            instanceId,
            database,
            pattern,
            excludePattern,
            type: selectedType,
          })
          setSaveViewModalOpen(false)
          addToast(`Saved view "${saved.name}"`, 'success')
        } catch (err) {
          addToast(getErrorMessage(err, `Failed to save view "${viewName}"`), 'error')
        }
      })()
    },
    [createView, instanceId, database, pattern, excludePattern, selectedType, addToast],
  )

  const handleExportKeys = useCallback(
    (format: KeyExportFormat) => {
      const prepared = prepareKeyExport(keys, selectedKeySet, format, {
        instanceId,
        database,
        pattern,
        excludePattern,
        type: selectedType,
      })
      triggerFileDownload(prepared.content, prepared.filename, prepared.mimeType)
      addToast(`Exported ${prepared.count} keys as ${format.toUpperCase()}`, 'success')
    },
    [keys, selectedKeySet, instanceId, database, pattern, excludePattern, selectedType, addToast],
  )

  const handleConfirmBulkDelete = useCallback(() => {
    const keysToDelete = Array.from(selectedKeySet)
    const deletedKeySet = new Set(keysToDelete)
    setConfirmBulkDeleteOpen(false)
    void (async () => {
      try {
        const result = await bulkOperation.mutateAsync({ operation: 'DELETE', keys: keysToDelete })
        onClearIfSelectedInSet(deletedKeySet)
        removeSelectedKeys(deletedKeySet)
        addToast(`Deleted ${result.affectedCount} keys`, 'success')
      } catch (err) {
        addToast(getErrorMessage(err, 'Failed to delete selected keys'), 'error')
      }
    })()
  }, [selectedKeySet, bulkOperation, onClearIfSelectedInSet, removeSelectedKeys, addToast])

  return {
    selectedKeySet,
    toggleSelectKey,
    toggleSelectAllVisible,
    removeSelectedKeys,
    createModalOpen,
    saveViewModalOpen,
    confirmBulkDeleteOpen,
    isCreatingKey: createKey.isPending,
    isSavingView: createView.isPending,
    openCreateModal,
    closeCreateModal,
    openSaveViewModal,
    closeSaveViewModal,
    openBulkDeleteModal,
    closeBulkDeleteModal,
    handleCreateKey,
    handleSaveView,
    handleExportKeys,
    handleConfirmBulkDelete,
  }
}
