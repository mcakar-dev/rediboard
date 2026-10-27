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
import { useUiStore } from '@/stores/uiStore'
import type { CollectionKeySectionProps } from './CollectionKeyEditors'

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

  useEffect(() => {
    if (isError) {
      addToast(`Key "${keyName}" no longer exists or failed to load`, 'error')
      onMissingOrError(keyName)
    }
  }, [isError, keyName, addToast, onMissingOrError])

  if (isError) {
    return null
  }

  const handlePushElement = async (position: ListPushPosition, value: string) => {
    try {
      await pushListElements.mutateAsync({ position, values: [value] })
      addToast(`Pushed element to ${position.toLowerCase()}`, 'success')
    } catch {
      addToast('Failed to push element to list', 'error')
    }
  }

  const handleUpdateElement = async (index: number, value: string) => {
    try {
      await updateListElement.mutateAsync({ index, value })
      addToast(`Updated element at #${index}`, 'success')
    } catch {
      addToast(`Failed to update element at #${index}`, 'error')
    }
  }

  const handleRemoveElement = async (value: string) => {
    try {
      await removeListElement.mutateAsync(value)
      addToast(`Removed element "${value}"`, 'success')
    } catch {
      addToast(`Failed to remove element "${value}"`, 'error')
    }
  }

  return (
    <ListEditor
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
  const [patternState, setPatternState] = useState<{ keyName: string; pattern: string }>({
    keyName,
    pattern: DEFAULT_SCAN_PATTERN,
  })
  const appliedPattern =
    patternState.keyName === keyName ? patternState.pattern : DEFAULT_SCAN_PATTERN
  const addToast = useUiStore((state) => state.addToast)

  const {
    members,
    size,
    memoryUsageBytes,
    hasMore,
    isLoading,
    isFetchingNextPage,
    isError,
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

  useEffect(() => {
    if (isError) {
      addToast(`Key "${keyName}" no longer exists or failed to load`, 'error')
      onMissingOrError(keyName)
    }
  }, [isError, keyName, addToast, onMissingOrError])

  if (isError) {
    return null
  }

  const handleUpsertMember = async (member: string, score: number) => {
    try {
      await upsertZSetMember.mutateAsync({ member, score })
      addToast(`Saved member "${member}"`, 'success')
    } catch {
      addToast(`Failed to save member "${member}"`, 'error')
    }
  }

  const handleRemoveMember = async (member: string) => {
    try {
      await removeZSetMember.mutateAsync(member)
      addToast(`Removed member "${member}"`, 'success')
    } catch {
      addToast(`Failed to remove member "${member}"`, 'error')
    }
  }

  return (
    <SortedSetEditor
      members={members}
      size={size}
      memoryUsageBytes={memoryUsageBytes}
      hasMore={hasMore}
      isLoading={isLoading}
      isFetchingNextPage={isFetchingNextPage}
      isMutating={upsertZSetMember.isPending || removeZSetMember.isPending}
      readOnly={readOnly}
      onApplyPattern={(pattern) => setPatternState({ keyName, pattern })}
      onUpsertMember={(member, score) => void handleUpsertMember(member, score)}
      onRemoveMember={(member) => void handleRemoveMember(member)}
      onLoadMore={() => void loadMore()}
    />
  )
}
