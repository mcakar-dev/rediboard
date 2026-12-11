import { useEffect, useState } from 'react'
import { DEFAULT_STREAM_END, DEFAULT_STREAM_START } from '@/api/keys'
import { StreamViewer } from '@/components/key-editor/StreamViewer'
import { useStreamKeyDetail, useStreamKeyMutations } from '@/hooks/useStreamKey'
import { getErrorMessage, isNotFoundError } from '@/lib/errors'
import { useUiStore } from '@/stores/uiStore'
import type { CollectionKeySectionProps } from './CollectionKeyEditors'
import { KeyDetailErrorAlert } from './KeyDetailErrorAlert'

export function StreamKeyDetailSection({
  instanceId,
  database,
  keyName,
  readOnly,
  onMissingOrError,
}: CollectionKeySectionProps) {
  const [rangeState, setRangeState] = useState<{
    start: string
    end: string
  }>({
    start: DEFAULT_STREAM_START,
    end: DEFAULT_STREAM_END,
  })
  const addToast = useUiStore((state) => state.addToast)

  const {
    entries,
    length,
    memoryUsageBytes,
    hasMore,
    isLoading,
    isFetchingNextPage,
    isError,
    error,
    refetch,
    loadMore,
  } = useStreamKeyDetail({
    instanceId,
    database,
    keyName,
    start: rangeState.start,
    end: rangeState.end,
  })

  const { addStreamEntry, deleteStreamEntry } = useStreamKeyMutations(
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
        message={getErrorMessage(error, `Failed to load stream key "${keyName}".`)}
        onRetry={() => void refetch()}
      />
    )
  }

  const handleAddEntry = async (id: string, fields: Record<string, string>) => {
    try {
      const created = await addStreamEntry.mutateAsync({ id, fields })
      addToast(`Added stream entry "${created.entryId}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, 'Failed to add stream entry'), 'error')
    }
  }

  const handleDeleteEntry = async (id: string) => {
    try {
      await deleteStreamEntry.mutateAsync(id)
      addToast(`Deleted stream entry "${id}"`, 'success')
    } catch (err) {
      addToast(getErrorMessage(err, `Failed to delete stream entry "${id}"`), 'error')
    }
  }

  return (
    <StreamViewer
      key={keyName}
      entries={entries}
      length={length}
      memoryUsageBytes={memoryUsageBytes}
      hasMore={hasMore}
      isLoading={isLoading}
      isFetchingNextPage={isFetchingNextPage}
      isMutating={addStreamEntry.isPending || deleteStreamEntry.isPending}
      readOnly={readOnly}
      onApplyRange={(start, end) => setRangeState({ start, end })}
      onAddEntry={(id, fields) => void handleAddEntry(id, fields)}
      onDeleteEntry={(id) => void handleDeleteEntry(id)}
      onLoadMore={() => void loadMore()}
    />
  )
}
