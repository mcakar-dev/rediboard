import { useEffect, useState } from 'react'
import { DEFAULT_SCAN_PATTERN } from '@/api/keys'
import { HashEditor } from '@/components/key-editor/HashEditor'
import { SetEditor } from '@/components/key-editor/SetEditor'
import {
  useCollectionKeyMutations,
  useHashKeyDetail,
  useSetKeyDetail,
} from '@/hooks/useCollectionKey'
import { getErrorMessage, isNotFoundError } from '@/lib/errors'
import { useUiStore } from '@/stores/uiStore'
import { KeyDetailErrorAlert } from './KeyDetailErrorAlert'

export interface CollectionKeySectionProps {
  instanceId: string
  database: number
  keyName: string
  readOnly: boolean
  onMissingOrError: (keyName: string) => void
}

export function HashKeyDetailSection({
  instanceId,
  database,
  keyName,
  readOnly,
  onMissingOrError,
}: CollectionKeySectionProps) {
  const [appliedPattern, setAppliedPattern] = useState(DEFAULT_SCAN_PATTERN)
  const addToast = useUiStore((state) => state.addToast)

  const {
    entries,
    fieldCount,
    memoryUsageBytes,
    hasMore,
    isLoading,
    isFetchingNextPage,
    isError,
    error,
    refetch,
    loadMore,
  } = useHashKeyDetail({
    instanceId,
    database,
    keyName,
    pattern: appliedPattern,
  })

  const { upsertHashField, deleteHashField } = useCollectionKeyMutations(
    instanceId,
    database,
    keyName,
  )

  const isMissingKeyError = isError && isNotFoundError(error)

  useEffect(() => {
    if (isMissingKeyError) {
      addToast(`Key "${keyName}" no longer exists`, 'error')
      onMissingOrError(keyName)
    }
  }, [isMissingKeyError, keyName, addToast, onMissingOrError])

  if (isMissingKeyError) {
    return null
  }

  if (isError) {
    return (
      <KeyDetailErrorAlert
        message={getErrorMessage(error, `Failed to load hash key "${keyName}".`)}
        onRetry={() => void refetch()}
      />
    )
  }

  const handleUpsertField = async (field: string, value: string) => {
    try {
      await upsertHashField.mutateAsync({ field, value })
      addToast(`Saved field "${field}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to save field "${field}"`), 'error')
    }
  }

  const handleDeleteField = async (field: string) => {
    try {
      await deleteHashField.mutateAsync(field)
      addToast(`Deleted field "${field}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to delete field "${field}"`), 'error')
    }
  }

  return (
    <HashEditor
      key={keyName}
      entries={entries}
      fieldCount={fieldCount}
      memoryUsageBytes={memoryUsageBytes}
      hasMore={hasMore}
      isLoading={isLoading}
      isFetchingNextPage={isFetchingNextPage}
      isMutating={upsertHashField.isPending || deleteHashField.isPending}
      readOnly={readOnly}
      onApplyPattern={setAppliedPattern}
      onUpsertField={(field, value) => void handleUpsertField(field, value)}
      onDeleteField={(field) => void handleDeleteField(field)}
      onLoadMore={() => void loadMore()}
    />
  )
}

export function SetKeyDetailSection({
  instanceId,
  database,
  keyName,
  readOnly,
  onMissingOrError,
}: CollectionKeySectionProps) {
  const [appliedPattern, setAppliedPattern] = useState(DEFAULT_SCAN_PATTERN)
  const addToast = useUiStore((state) => state.addToast)

  const {
    members,
    size,
    memoryUsageBytes,
    hasMore,
    isLoading,
    isFetchingNextPage,
    isError,
    error,
    refetch,
    loadMore,
  } = useSetKeyDetail({
    instanceId,
    database,
    keyName,
    pattern: appliedPattern,
  })

  const { addSetMembers, removeSetMember } = useCollectionKeyMutations(
    instanceId,
    database,
    keyName,
  )

  const isMissingKeyError = isError && isNotFoundError(error)

  useEffect(() => {
    if (isMissingKeyError) {
      addToast(`Key "${keyName}" no longer exists`, 'error')
      onMissingOrError(keyName)
    }
  }, [isMissingKeyError, keyName, addToast, onMissingOrError])

  if (isMissingKeyError) {
    return null
  }

  if (isError) {
    return (
      <KeyDetailErrorAlert
        message={getErrorMessage(error, `Failed to load set key "${keyName}".`)}
        onRetry={() => void refetch()}
      />
    )
  }

  const handleAddMember = async (member: string) => {
    try {
      await addSetMembers.mutateAsync({ members: [member] })
      addToast(`Added member "${member}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to add member "${member}"`), 'error')
    }
  }

  const handleRemoveMember = async (member: string) => {
    try {
      await removeSetMember.mutateAsync(member)
      addToast(`Removed member "${member}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to remove member "${member}"`), 'error')
    }
  }

  return (
    <SetEditor
      key={keyName}
      members={members}
      size={size}
      memoryUsageBytes={memoryUsageBytes}
      hasMore={hasMore}
      isLoading={isLoading}
      isFetchingNextPage={isFetchingNextPage}
      isMutating={addSetMembers.isPending || removeSetMember.isPending}
      readOnly={readOnly}
      onApplyPattern={setAppliedPattern}
      onAddMember={(member) => void handleAddMember(member)}
      onRemoveMember={(member) => void handleRemoveMember(member)}
      onLoadMore={() => void loadMore()}
    />
  )
}
