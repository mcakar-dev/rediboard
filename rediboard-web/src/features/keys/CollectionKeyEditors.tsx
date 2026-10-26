import { useEffect, useState } from 'react'
import { DEFAULT_SCAN_PATTERN } from '@/api/keys'
import { HashEditor } from '@/components/key-editor/HashEditor'
import { SetEditor } from '@/components/key-editor/SetEditor'
import {
  useCollectionKeyMutations,
  useHashKeyDetail,
  useSetKeyDetail,
} from '@/hooks/useCollectionKey'
import { useUiStore } from '@/stores/uiStore'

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
  const [patternState, setPatternState] = useState<{ keyName: string; pattern: string }>({
    keyName,
    pattern: DEFAULT_SCAN_PATTERN,
  })
  const appliedPattern =
    patternState.keyName === keyName ? patternState.pattern : DEFAULT_SCAN_PATTERN
  const addToast = useUiStore((state) => state.addToast)

  const {
    entries,
    fieldCount,
    memoryUsageBytes,
    hasMore,
    isLoading,
    isFetchingNextPage,
    isError,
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

  useEffect(() => {
    if (isError) {
      addToast(`Key "${keyName}" no longer exists or failed to load`, 'error')
      onMissingOrError(keyName)
    }
  }, [isError, keyName, addToast, onMissingOrError])

  if (isError) {
    return null
  }

  const handleUpsertField = async (field: string, value: string) => {
    try {
      await upsertHashField.mutateAsync({ field, value })
      addToast(`Saved field "${field}"`, 'success')
    } catch {
      addToast(`Failed to save field "${field}"`, 'error')
    }
  }

  const handleDeleteField = async (field: string) => {
    try {
      await deleteHashField.mutateAsync(field)
      addToast(`Deleted field "${field}"`, 'success')
    } catch {
      addToast(`Failed to delete field "${field}"`, 'error')
    }
  }

  return (
    <HashEditor
      entries={entries}
      fieldCount={fieldCount}
      memoryUsageBytes={memoryUsageBytes}
      hasMore={hasMore}
      isLoading={isLoading}
      isFetchingNextPage={isFetchingNextPage}
      isMutating={upsertHashField.isPending || deleteHashField.isPending}
      readOnly={readOnly}
      onApplyPattern={(pattern) => setPatternState({ keyName, pattern })}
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

  useEffect(() => {
    if (isError) {
      addToast(`Key "${keyName}" no longer exists or failed to load`, 'error')
      onMissingOrError(keyName)
    }
  }, [isError, keyName, addToast, onMissingOrError])

  if (isError) {
    return null
  }

  const handleAddMember = async (member: string) => {
    try {
      await addSetMembers.mutateAsync({ members: [member] })
      addToast(`Added member "${member}"`, 'success')
    } catch {
      addToast(`Failed to add member "${member}"`, 'error')
    }
  }

  const handleRemoveMember = async (member: string) => {
    try {
      await removeSetMember.mutateAsync(member)
      addToast(`Removed member "${member}"`, 'success')
    } catch {
      addToast(`Failed to remove member "${member}"`, 'error')
    }
  }

  return (
    <SetEditor
      members={members}
      size={size}
      memoryUsageBytes={memoryUsageBytes}
      hasMore={hasMore}
      isLoading={isLoading}
      isFetchingNextPage={isFetchingNextPage}
      isMutating={addSetMembers.isPending || removeSetMember.isPending}
      readOnly={readOnly}
      onApplyPattern={(pattern) => setPatternState({ keyName, pattern })}
      onAddMember={(member) => void handleAddMember(member)}
      onRemoveMember={(member) => void handleRemoveMember(member)}
      onLoadMore={() => void loadMore()}
    />
  )
}
