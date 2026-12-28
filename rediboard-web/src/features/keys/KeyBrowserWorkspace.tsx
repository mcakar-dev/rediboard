import { useCallback, useMemo, useState } from 'react'
import type { RedisDataType } from '@/api/types'
import { ErrorBoundary } from '@/components/common/ErrorBoundary'
import { useKeyScan } from '@/hooks/useKeyScan'
import { KeyBrowserListPanel } from './KeyBrowserListPanel'
import { KeyBrowserModals } from './KeyBrowserModals'
import { KeyBrowserToolbar, type KeyViewMode } from './KeyBrowserToolbar'
import { KeyDetailPanel } from './KeyDetailPanel'
import { buildKeyColumns } from './keyColumns'
import { useKeyBrowserActions } from './useKeyBrowserActions'
import { useKeyDetailSelection } from './useKeyDetailSelection'

export interface KeyBrowserWorkspaceProps {
  instanceId: string
  database: number
  isReadOnly: boolean
  initialPattern: string
  initialExcludePattern?: string
  initialType?: RedisDataType
}

export function KeyBrowserWorkspace({
  instanceId,
  database,
  isReadOnly,
  initialPattern,
  initialExcludePattern,
  initialType,
}: KeyBrowserWorkspaceProps) {
  const [appliedPattern, setAppliedPattern] = useState(initialPattern)
  const [appliedExcludePattern, setAppliedExcludePattern] = useState<string | undefined>(
    initialExcludePattern,
  )
  const [selectedType, setSelectedType] = useState<RedisDataType | undefined>(initialType)
  const [viewMode, setViewMode] = useState<KeyViewMode>('flat')

  const { keys, totalEstimate, hasMore, isLoading, isFetchingNextPage, isError, loadMore, refetch } =
    useKeyScan({
      instanceId,
      database,
      pattern: appliedPattern,
      excludePattern: appliedExcludePattern,
      type: selectedType,
    })

  const {
    activeKeyDetail,
    selectKeyFromList,
    pinCreatedKey,
    clearPinnedCreate,
    closeDetail,
    clearIfSelectedInSet,
  } = useKeyDetailSelection({ keys, isLoading, isError })

  const {
    selectedKeySet,
    toggleSelectKey,
    toggleSelectAllVisible,
    removeSelectedKeys,
    createModalOpen,
    saveViewModalOpen,
    confirmBulkDeleteOpen,
    isCreatingKey,
    isSavingView,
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
  } = useKeyBrowserActions({
    instanceId,
    database,
    pattern: appliedPattern,
    excludePattern: appliedExcludePattern,
    selectedType,
    keys,
    onPinCreatedKey: pinCreatedKey,
    onClearIfSelectedInSet: clearIfSelectedInSet,
  })

  const columns = useMemo(
    () =>
      buildKeyColumns({
        onToggleSelectKey: toggleSelectKey,
        onSelectKeyDetail: selectKeyFromList,
        readOnly: isReadOnly,
      }),
    [toggleSelectKey, selectKeyFromList, isReadOnly],
  )

  const allVisibleSelected = keys.length > 0 && keys.every((item) => selectedKeySet.has(item.key))
  const tableMeta = useMemo(
    () => ({
      selectedKeys: selectedKeySet,
      allVisibleSelected,
      hasVisibleKeys: keys.length > 0,
      onToggleSelectAll: toggleSelectAllVisible,
      isCompact: Boolean(activeKeyDetail),
    }),
    [selectedKeySet, allVisibleSelected, keys.length, toggleSelectAllVisible, activeKeyDetail],
  )

  const handleSingleKeyDeleted = useCallback(
    (deletedKey: string) => {
      removeSelectedKeys(new Set([deletedKey]))
      closeDetail()
      void refetch()
    },
    [removeSelectedKeys, closeDetail, refetch],
  )

  const handleApplyFilters = useCallback(
    (pattern: string, excludePattern?: string) => {
      if (pattern !== appliedPattern || excludePattern !== appliedExcludePattern) {
        closeDetail()
      } else {
        clearPinnedCreate()
      }
      setAppliedPattern(pattern)
      setAppliedExcludePattern(excludePattern)
    },
    [appliedPattern, appliedExcludePattern, closeDetail, clearPinnedCreate],
  )

  const handleSelectType = useCallback(
    (type: RedisDataType | undefined) => {
      if (type !== selectedType) {
        closeDetail()
      } else {
        clearPinnedCreate()
      }
      setSelectedType(type)
    },
    [selectedType, closeDetail, clearPinnedCreate],
  )

  const handleRefresh = useCallback(() => {
    clearPinnedCreate()
    void refetch()
  }, [clearPinnedCreate, refetch])

  const handleLoadMore = useCallback(() => {
    void loadMore()
  }, [loadMore])

  return (
    <div className="flex min-h-0 flex-1 flex-col gap-4 overflow-hidden">
      <KeyBrowserToolbar
        readOnly={isReadOnly}
        selectedCount={selectedKeySet.size}
        visibleCount={keys.length}
        totalEstimate={totalEstimate}
        appliedPattern={appliedPattern}
        appliedExcludePattern={appliedExcludePattern}
        selectedType={selectedType}
        viewMode={viewMode}
        onApplyFilters={handleApplyFilters}
        onRefresh={handleRefresh}
        onSelectType={handleSelectType}
        onChangeViewMode={setViewMode}
        onOpenCreateModal={openCreateModal}
        onOpenSaveViewModal={openSaveViewModal}
        onExportKeys={handleExportKeys}
        onRequestBulkDelete={openBulkDeleteModal}
      />
      <div
        className={
          activeKeyDetail
            ? 'grid min-h-0 flex-1 grid-cols-1 gap-4 overflow-y-auto lg:grid-cols-[minmax(0,2fr)_minmax(0,3fr)] lg:overflow-hidden'
            : 'flex min-h-0 flex-1 flex-col gap-4 overflow-hidden'
        }
      >
        <KeyBrowserListPanel
          keys={keys}
          columns={columns}
          tableMeta={tableMeta}
          activeKeyName={activeKeyDetail?.key}
          viewMode={viewMode}
          hasMore={hasMore}
          isLoading={isLoading}
          isFetchingNextPage={isFetchingNextPage}
          isError={isError}
          onRetry={handleRefresh}
          onLoadMore={handleLoadMore}
          onSelectKey={selectKeyFromList}
        />
        {activeKeyDetail && (
          <ErrorBoundary key={activeKeyDetail.key} fallbackTitle="Failed to render key details">
            <KeyDetailPanel
              instanceId={instanceId}
              database={database}
              selectedKey={activeKeyDetail}
              readOnly={isReadOnly}
              onClose={closeDetail}
              onDeleted={handleSingleKeyDeleted}
            />
          </ErrorBoundary>
        )}
      </div>
      <KeyBrowserModals
        instanceId={instanceId}
        database={database}
        pattern={appliedPattern}
        excludePattern={appliedExcludePattern}
        selectedType={selectedType}
        selectedCount={selectedKeySet.size}
        createModalOpen={createModalOpen}
        saveViewModalOpen={saveViewModalOpen}
        confirmBulkDeleteOpen={confirmBulkDeleteOpen}
        isCreatingKey={isCreatingKey}
        isSavingView={isSavingView}
        onCloseCreateModal={closeCreateModal}
        onCreateKey={handleCreateKey}
        onCloseSaveViewModal={closeSaveViewModal}
        onSaveView={handleSaveView}
        onConfirmBulkDelete={handleConfirmBulkDelete}
        onCancelBulkDelete={closeBulkDeleteModal}
      />
    </div>
  )
}
