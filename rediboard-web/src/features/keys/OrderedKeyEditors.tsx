import { useEffect, useState } from 'react'
import { DEFAULT_SCAN_PATTERN } from '@/api/keys'
import type { ListPushPosition } from '@/api/types'
import { ListEditor } from '@/components/key-editor/ListEditor'
import { SortedSetEditor } from '@/components/key-editor/SortedSetEditor'
import {
  useListKeyDetail,
  useOrderedKeyMutations,
  useZSetKeyDetail,
} from '@/hooks/useOrderedKey'
import { getErrorMessage, isNotFoundError } from '@/lib/errors'
import { useUiStore } from '@/stores/uiStore'
import type { CollectionKeySectionProps } from './CollectionKeyEditors'
import { KeyDetailErrorAlert } from './KeyDetailErrorAlert'

export function ListKeyDetailSection({
  instanceId,
  database,
  keyName,
  readOnly,
  onMissingOrError,
}: CollectionKeySectionProps) {
  const addToast = useUiStore((state) => state.addToast)

  const {
    elements,
    length,
    memoryUsageBytes,
    hasMore,
    isLoading,
    isFetchingNextPage,
    isError,
    error,
    refetch,
    loadMore,
  } = useListKeyDetail({
    instanceId,
    database,
    keyName,
  })

  const { pushListElements, updateListElement, removeListElement } = useOrderedKeyMutations(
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
        message={getErrorMessage(error, `Failed to load list key "${keyName}".`)}
        onRetry={() => void refetch()}
      />
    )
  }

  const handlePushElement = async (position: ListPushPosition, value: string) => {
    try {
      await pushListElements.mutateAsync({ position, values: [value] })
      addToast(`Pushed element to ${position.toLowerCase()}`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, 'Failed to push element to list'), 'error')
    }
  }

  const handleUpdateElement = async (index: number, value: string) => {
    try {
      await updateListElement.mutateAsync({ index, value })
      addToast(`Updated element at #${index}`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to update element at #${index}`), 'error')
    }
  }

  const handleRemoveElement = async (value: string) => {
    try {
      await removeListElement.mutateAsync(value)
      addToast(`Removed element "${value}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to remove element "${value}"`), 'error')
    }
  }

  return (
    <ListEditor
      key={keyName}
      elements={elements}
      length={length}
      memoryUsageBytes={memoryUsageBytes}
      hasMore={hasMore}
      isLoading={isLoading}
      isFetchingNextPage={isFetchingNextPage}
      isMutating={
        pushListElements.isPending || updateListElement.isPending || removeListElement.isPending
      }
      readOnly={readOnly}
      onPushElement={(position, value) => void handlePushElement(position, value)}
      onUpdateElement={(index, value) => void handleUpdateElement(index, value)}
      onRemoveElement={(value) => void handleRemoveElement(value)}
      onLoadMore={() => void loadMore()}
    />
  )
}

export function ZSetKeyDetailSection({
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
  } = useZSetKeyDetail({
    instanceId,
    database,
    keyName,
    pattern: appliedPattern,
  })

  const { upsertZSetMember, removeZSetMember } = useOrderedKeyMutations(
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
        message={getErrorMessage(error, `Failed to load sorted set key "${keyName}".`)}
        onRetry={() => void refetch()}
      />
    )
  }

  const handleUpsertMember = async (member: string, score: number) => {
    try {
      await upsertZSetMember.mutateAsync({ member, score })
      addToast(`Saved member "${member}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to save member "${member}"`), 'error')
    }
  }

  const handleRemoveMember = async (member: string) => {
    try {
      await removeZSetMember.mutateAsync(member)
      addToast(`Removed member "${member}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to remove member "${member}"`), 'error')
    }
  }

  return (
    <SortedSetEditor
      key={keyName}
      members={members}
      size={size}
      memoryUsageBytes={memoryUsageBytes}
      hasMore={hasMore}
      isLoading={isLoading}
      isFetchingNextPage={isFetchingNextPage}
      isMutating={upsertZSetMember.isPending || removeZSetMember.isPending}
      readOnly={readOnly}
      onApplyPattern={setAppliedPattern}
      onUpsertMember={(member, score) => void handleUpsertMember(member, score)}
      onRemoveMember={(member) => void handleRemoveMember(member)}
      onLoadMore={() => void loadMore()}
    />
  )
}
