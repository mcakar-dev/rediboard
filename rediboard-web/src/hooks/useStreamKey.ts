import { useMemo } from 'react'
import { useInfiniteQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import {
  DEFAULT_SCAN_COUNT,
  DEFAULT_STREAM_END,
  DEFAULT_STREAM_START,
  addStreamEntry,
  deleteStreamEntry,
  fetchStreamKeyDetail,
} from '@/api/keys'
import type { CreateStreamEntryPayload, StreamEntry } from '@/api/types'

export interface UseStreamKeyDetailOptions {
  instanceId: string | null
  database: number
  keyName: string | null
  start?: string
  end?: string
  count?: number
}

export function useStreamKeyDetail({
  instanceId,
  database,
  keyName,
  start = DEFAULT_STREAM_START,
  end = DEFAULT_STREAM_END,
  count = DEFAULT_SCAN_COUNT,
}: UseStreamKeyDetailOptions) {
  const normalizedStart = start.trim() || DEFAULT_STREAM_START
  const normalizedEnd = end.trim() || DEFAULT_STREAM_END

  const query = useInfiniteQuery({
    queryKey: [
      'key-detail',
      instanceId,
      database,
      keyName,
      'stream',
      normalizedStart,
      normalizedEnd,
      count,
    ],
    queryFn: ({ pageParam, signal }) =>
      fetchStreamKeyDetail(
        {
          instanceId: instanceId as string,
          database,
          name: keyName as string,
          start: pageParam,
          end: normalizedEnd,
          count,
        },
        { signal },
      ),
    initialPageParam: normalizedStart,
    getNextPageParam: (lastPage) =>
      lastPage.hasMore && lastPage.nextId ? lastPage.nextId : undefined,
    enabled: Boolean(instanceId && keyName),
    retry: false,
  })

  const entries = useMemo<StreamEntry[]>(() => {
    if (!query.data) {
      return []
    }
    const merged = new Map<string, Record<string, string>>()
    for (const page of query.data.pages) {
      for (const entry of page.value) {
        merged.set(entry.id, entry.fields)
      }
    }
    return Array.from(merged.entries(), ([id, fields]) => ({ id, fields }))
  }, [query.data])

  const pages = query.data?.pages
  const latestPage = pages && pages.length > 0 ? pages[pages.length - 1] : null

  return {
    entries,
    length: latestPage ? latestPage.length : 0,
    memoryUsageBytes: latestPage ? latestPage.memoryUsageBytes : 0,
    ttl: latestPage ? latestPage.ttl : null,
    hasMore: Boolean(query.hasNextPage),
    isLoading: query.isLoading,
    isFetchingNextPage: query.isFetchingNextPage,
    isError: query.isError,
    error: query.error,
    refetch: query.refetch,
    loadMore: query.fetchNextPage,
  }
}

export function useStreamKeyMutations(
  instanceId: string,
  database: number,
  keyName: string,
) {
  const queryClient = useQueryClient()

  const invalidateKeyDetail = async () => {
    await queryClient.invalidateQueries({
      queryKey: ['key-detail', instanceId, database, keyName],
    })
    await queryClient.invalidateQueries({
      queryKey: ['keys', instanceId, database],
    })
  }

  const addEntryMutation = useMutation({
    mutationFn: (payload: CreateStreamEntryPayload) =>
      addStreamEntry(instanceId, database, keyName, payload),
    onSuccess: invalidateKeyDetail,
  })

  const deleteEntryMutation = useMutation({
    mutationFn: (id: string) => deleteStreamEntry(instanceId, database, keyName, id),
    onSuccess: invalidateKeyDetail,
  })

  return {
    addStreamEntry: addEntryMutation,
    deleteStreamEntry: deleteEntryMutation,
  }
}
