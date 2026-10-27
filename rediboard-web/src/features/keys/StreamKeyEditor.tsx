import { useEffect, useState } from 'react'
import { DEFAULT_STREAM_END, DEFAULT_STREAM_START } from '@/api/keys'
import { StreamViewer } from '@/components/key-editor/StreamViewer'
import { useStreamKeyDetail, useStreamKeyMutations } from '@/hooks/useStreamKey'
import { useUiStore } from '@/stores/uiStore'
import type { CollectionKeySectionProps } from './CollectionKeyEditors'

export function StreamKeyDetailSection({
  instanceId,
  database,
  keyName,
  readOnly,
  onMissingOrError,
}: CollectionKeySectionProps) {
  const [rangeState, setRangeState] = useState<{
    keyName: string
    start: string
    end: string
  }>({
    keyName,
    start: DEFAULT_STREAM_START,
    end: DEFAULT_STREAM_END,
  })
  const appliedStart =
    rangeState.keyName === keyName ? rangeState.start : DEFAULT_STREAM_START
  const appliedEnd =
    rangeState.keyName === keyName ? rangeState.end : DEFAULT_STREAM_END
  const addToast = useUiStore((state) => state.addToast)

  const {
    entries,
    length,
    memoryUsageBytes,
    hasMore,
    isLoading,
    isFetchingNextPage,
    isError,
    loadMore,
  } = useStreamKeyDetail({
    instanceId,
    database,
    keyName,
    start: appliedStart,
    end: appliedEnd,
  })

  const { addStreamEntry, deleteStreamEntry } = useStreamKeyMutations(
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

  const handleAddEntry = async (id: string, fields: Record<string, string>) => {
    try {
      const created = await addStreamEntry.mutateAsync({ id, fields })
      addToast(`Added stream entry "${created.entryId}"`, 'success')
    } catch {
      addToast('Failed to add stream entry', 'error')
    }
  }

  const handleDeleteEntry = async (id: string) => {
    try {
      await deleteStreamEntry.mutateAsync(id)
      addToast(`Deleted stream entry "${id}"`, 'success')
    } catch {
      addToast(`Failed to delete stream entry "${id}"`, 'error')
    }
  }

  return (
    <StreamViewer
      entries={entries}
      length={length}
      memoryUsageBytes={memoryUsageBytes}
      hasMore={hasMore}
      isLoading={isLoading}
      isFetchingNextPage={isFetchingNextPage}
      isMutating={addStreamEntry.isPending || deleteStreamEntry.isPending}
      readOnly={readOnly}
      onApplyRange={(start, end) => setRangeState({ keyName, start, end })}
      onAddEntry={(id, fields) => void handleAddEntry(id, fields)}
      onDeleteEntry={(id) => void handleDeleteEntry(id)}
      onLoadMore={() => void loadMore()}
    />
  )
}
