import { useCallback, useEffect, useMemo, useState } from 'react'
import { useParams } from 'react-router-dom'
import { DEFAULT_SCAN_PATTERN } from '@/api/keys'
import type { KeySummary, RedisDataType } from '@/api/types'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable } from '@/components/data-table/DataTable'
import { useInstances } from '@/hooks/useInstances'
import { useKeyScan } from '@/hooks/useKeyScan'
import { useKeyMutations } from '@/hooks/useStringKey'
import { isValidDatabaseIndex, useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { CreateKeyModal } from './CreateKeyModal'
import { KeyBrowserToolbar, type KeyViewMode } from './KeyBrowserToolbar'
import { KeyDetailPanel } from './KeyDetailPanel'
import { KeyTreeView } from './KeyTreeView'
import { buildKeyColumns } from './keyColumns'

function useResolvedBrowserTarget() {
  const { instanceId: routeInstanceId, db: routeDb } = useParams<{ instanceId?: string; db?: string }>()
  const { activeInstanceId, activeDatabase, setActiveInstanceId, setActiveDatabase } = useInstanceStore()
  const parsedRouteDb = routeDb !== undefined ? Number(routeDb) : Number.NaN
  const hasValidRouteDb = isValidDatabaseIndex(parsedRouteDb)

  useEffect(() => {
    if (routeInstanceId && routeInstanceId !== activeInstanceId) {
      setActiveInstanceId(routeInstanceId)
    }
    if (hasValidRouteDb && parsedRouteDb !== activeDatabase) {
      setActiveDatabase(parsedRouteDb)
    }
  }, [routeInstanceId, hasValidRouteDb, parsedRouteDb, activeInstanceId, activeDatabase, setActiveInstanceId, setActiveDatabase])

  const resolvedInstanceId = routeInstanceId ?? activeInstanceId
  const resolvedDatabase = hasValidRouteDb ? parsedRouteDb : activeDatabase
  const { data: instances } = useInstances()
  const activeInstance = instances?.find((instance) => instance.id === resolvedInstanceId)

  return { resolvedInstanceId, resolvedDatabase, isReadOnly: Boolean(activeInstance?.readOnly) }
}

export function KeyBrowser() {
  const { resolvedInstanceId, resolvedDatabase, isReadOnly } = useResolvedBrowserTarget()
  const addToast = useUiStore((state) => state.addToast)

  const [appliedPattern, setAppliedPattern] = useState(DEFAULT_SCAN_PATTERN)
  const [selectedType, setSelectedType] = useState<RedisDataType | undefined>(undefined)
  const [viewMode, setViewMode] = useState<KeyViewMode>('flat')
  const [selectedKeyDetail, setSelectedKeyDetail] = useState<KeySummary | null>(null)
  const [selectedKeySet, setSelectedKeySet] = useState<Set<string>>(() => new Set())
  const [createModalOpen, setCreateModalOpen] = useState(false)
  const [confirmBulkDeleteOpen, setConfirmBulkDeleteOpen] = useState(false)

  const { keys, totalEstimate, hasMore, isLoading, isFetchingNextPage, isError, loadMore, refetch } =
    useKeyScan({ instanceId: resolvedInstanceId, database: resolvedDatabase, pattern: appliedPattern, type: selectedType })

  const { createKey, bulkOperation } = useKeyMutations(resolvedInstanceId, resolvedDatabase)

  const handleToggleSelectKey = useCallback((keyName: string) => {
    setSelectedKeySet((previous) => {
      const next = new Set(previous)
      if (next.has(keyName)) next.delete(keyName)
      else next.add(keyName)
      return next
    })
  }, [])

  const columns = useMemo(
    () =>
      buildKeyColumns({
        selectedKeys: selectedKeySet,
        onToggleSelectKey: handleToggleSelectKey,
        onSelectKeyDetail: (item) => setSelectedKeyDetail(item),
        readOnly: isReadOnly,
      }),
    [selectedKeySet, handleToggleSelectKey, isReadOnly],
  )

  const handleSingleKeyDeleted = useCallback((deletedKey: string) => {
    setSelectedKeySet((previous) => {
      const next = new Set(previous)
      next.delete(deletedKey)
      return next
    })
    setSelectedKeyDetail(null)
    void refetch()
  }, [refetch])

  if (!resolvedInstanceId) {
    return <p>Select an instance to browse keys.</p>
  }

  const handleCreateKey = async (payload: { key: string; value: string; ttl?: number }) => {
    try {
      const created = await createKey.mutateAsync({ ...payload, type: 'string' })
      setCreateModalOpen(false)
      setSelectedKeyDetail({ key: created.key, type: created.type, ttl: created.ttl })
      addToast(`Created key "${created.key}"`, 'success')
    } catch {
      addToast(`Failed to create key "${payload.key}"`, 'error')
    }
  }

  const handleConfirmBulkDelete = async () => {
    const keysToDelete = Array.from(selectedKeySet)
    setConfirmBulkDeleteOpen(false)
    try {
      const result = await bulkOperation.mutateAsync({ operation: 'DELETE', keys: keysToDelete })
      setSelectedKeyDetail((current) => (current && selectedKeySet.has(current.key) ? null : current))
      setSelectedKeySet(new Set())
      addToast(`Deleted ${result.affectedCount} keys`, 'success')
    } catch {
      addToast('Failed to delete selected keys', 'error')
    }
  }

  return (
    <div className="flex min-h-0 flex-1 flex-col gap-4 overflow-hidden">
      <KeyBrowserToolbar
        readOnly={isReadOnly}
        selectedCount={selectedKeySet.size}
        visibleCount={keys.length}
        totalEstimate={totalEstimate}
        selectedType={selectedType}
        viewMode={viewMode}
        onApplyPattern={setAppliedPattern}
        onRefresh={() => void refetch()}
        onSelectType={setSelectedType}
        onChangeViewMode={setViewMode}
        onOpenCreateModal={() => setCreateModalOpen(true)}
        onRequestBulkDelete={() => setConfirmBulkDeleteOpen(true)}
      />
      {isLoading && <p>Scanning keys…</p>}
      {isError && (
        <div role="alert" className="space-y-3">
          <p>Failed to scan keys.</p>
          <button
            type="button"
            onClick={() => void refetch()}
            className="rounded bg-neutral-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Retry
          </button>
        </div>
      )}
      {!isLoading && !isError && keys.length === 0 && (
        <p>No keys found matching the current filter.</p>
      )}
      <div
        className={
          selectedKeyDetail
            ? 'grid min-h-0 flex-1 grid-cols-1 gap-4 overflow-y-auto lg:grid-cols-2 lg:overflow-hidden'
            : 'flex min-h-0 flex-1 flex-col gap-4 overflow-hidden'
        }
      >
        {!isLoading && !isError && keys.length > 0 && (
          <div
            aria-label="Key list panel"
            className="min-h-0 flex-1 space-y-2 overflow-y-auto pr-1"
          >
            {viewMode === 'flat' ? (
              <DataTable columns={columns} data={keys} />
            ) : (
              <KeyTreeView keys={keys} onSelectKey={(item) => setSelectedKeyDetail(item)} />
            )}
            {hasMore && (
              <div className="flex justify-center pt-2">
                <button
                  type="button"
                  disabled={isFetchingNextPage}
                  onClick={() => void loadMore()}
                  className="rounded border border-neutral-300 px-4 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 disabled:cursor-not-allowed disabled:opacity-60 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
                >
                  {isFetchingNextPage ? 'Loading more…' : 'Load More'}
                </button>
              </div>
            )}
          </div>
        )}
        {selectedKeyDetail && (
          <KeyDetailPanel
            instanceId={resolvedInstanceId}
            database={resolvedDatabase}
            selectedKey={keys.find((item) => item.key === selectedKeyDetail.key) ?? selectedKeyDetail}
            readOnly={isReadOnly}
            onClose={() => setSelectedKeyDetail(null)}
            onDeleted={handleSingleKeyDeleted}
          />
        )}
      </div>
      <CreateKeyModal
        open={createModalOpen}
        isSubmitting={createKey.isPending}
        onClose={() => setCreateModalOpen(false)}
        onCreate={(payload) => void handleCreateKey(payload)}
      />
      <ConfirmDialog
        open={confirmBulkDeleteOpen}
        title="Delete Selected Keys"
        message={`Are you sure you want to delete ${selectedKeySet.size} selected keys?`}
        confirmLabel="Delete"
        onConfirm={() => void handleConfirmBulkDelete()}
        onCancel={() => setConfirmBulkDeleteOpen(false)}
      />
    </div>
  )
}
