import type { RedisDataType } from '@/api/types'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { CreateKeyModal } from './CreateKeyModal'
import { SaveViewModal } from './SaveViewModal'

export interface KeyBrowserModalsProps {
  instanceId: string
  database: number
  pattern: string
  excludePattern?: string
  selectedType?: RedisDataType
  selectedCount: number
  createModalOpen: boolean
  saveViewModalOpen: boolean
  confirmBulkDeleteOpen: boolean
  isCreatingKey: boolean
  isSavingView: boolean
  onCloseCreateModal: () => void
  onCreateKey: (payload: { key: string; value: string; ttl?: number }) => void
  onCloseSaveViewModal: () => void
  onSaveView: (viewName: string) => void
  onConfirmBulkDelete: () => void
  onCancelBulkDelete: () => void
}

export function KeyBrowserModals({
  instanceId,
  database,
  pattern,
  excludePattern,
  selectedType,
  selectedCount,
  createModalOpen,
  saveViewModalOpen,
  confirmBulkDeleteOpen,
  isCreatingKey,
  isSavingView,
  onCloseCreateModal,
  onCreateKey,
  onCloseSaveViewModal,
  onSaveView,
  onConfirmBulkDelete,
  onCancelBulkDelete,
}: KeyBrowserModalsProps) {
  return (
    <>
      <CreateKeyModal
        open={createModalOpen}
        isSubmitting={isCreatingKey}
        onClose={onCloseCreateModal}
        onCreate={onCreateKey}
      />
      <SaveViewModal
        key={String(saveViewModalOpen)}
        open={saveViewModalOpen}
        isSubmitting={isSavingView}
        instanceId={instanceId}
        database={database}
        pattern={pattern}
        excludePattern={excludePattern}
        type={selectedType}
        onClose={onCloseSaveViewModal}
        onSave={onSaveView}
      />
      <ConfirmDialog
        open={confirmBulkDeleteOpen}
        title="Delete Selected Keys"
        message={`Are you sure you want to delete ${selectedCount} selected keys?`}
        confirmLabel="Delete"
        onConfirm={onConfirmBulkDelete}
        onCancel={onCancelBulkDelete}
      />
    </>
  )
}
