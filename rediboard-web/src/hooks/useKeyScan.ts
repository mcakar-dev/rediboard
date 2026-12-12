import { useCallback, useMemo } from 'react'
import { type InfiniteData, useInfiniteQuery, useQueryClient } from '@tanstack/react-query'
import { DEFAULT_SCAN_COUNT, DEFAULT_SCAN_PATTERN, INITIAL_SCAN_CURSOR, fetchKeys } from '@/api/keys'
import type { KeyScanResponse, KeySummary, RedisDataType } from '@/api/types'

export interface UseKeyScanOptions {
  instanceId: string | null
  database: number
  pattern?: string
  excludePattern?: string
  type?: RedisDataType
  count?: number
}

export function useKeyScan({
  instanceId,
  database,
  pattern = DEFAULT_SCAN_PATTERN,
  excludePattern,
  type,
  count = DEFAULT_SCAN_COUNT,
}: UseKeyScanOptions) {
  const normalizedPattern = pattern.trim() || DEFAULT_SCAN_PATTERN
  const normalizedExcludePattern = excludePattern?.trim() || undefined

  const queryClient = useQueryClient()
  const queryKey = useMemo(
    () => [
      'keys',
      instanceId,
      database,
      normalizedPattern,
      normalizedExcludePattern ?? null,
      type ?? null,
      count,
    ],
    [instanceId, database, normalizedPattern, normalizedExcludePattern, type, count],
  )

  const query = useInfiniteQuery({
    queryKey,
    queryFn: ({ pageParam, signal }) =>
      fetchKeys(
        {
          instanceId: instanceId as string,
          database,
          pattern: normalizedPattern,
          excludePattern: normalizedExcludePattern,
          type,
          cursor: pageParam,
          count,
        },
        { signal },
      ),
    initialPageParam: INITIAL_SCAN_CURSOR,
    getNextPageParam: (lastPage) => (lastPage.hasMore ? lastPage.cursor : undefined),
    enabled: Boolean(instanceId),
  })

  const keys = useMemo<KeySummary[]>(() => {
    if (!query.data) {
      return []
    }
    const seen = new Set<string>()
    const deduplicated: KeySummary[] = []
    for (const page of query.data.pages) {
      for (const item of page.keys) {
        if (!seen.has(item.key)) {
          seen.add(item.key)
          deduplicated.push(item)
        }
      }
    }
    return deduplicated
  }, [query.data])

  const { refetch: refetchQuery } = query
  const refetch = useCallback(() => {
    queryClient.setQueryData<InfiniteData<KeyScanResponse, string>>(queryKey, (previous) =>
      previous
        ? {
            pages: previous.pages.slice(0, 1),
            pageParams: previous.pageParams.slice(0, 1),
          }
        : previous,
    )
    void queryClient.invalidateQueries({
      queryKey: ['key-detail', instanceId, database],
    })
    return refetchQuery()
  }, [queryClient, queryKey, instanceId, database, refetchQuery])

  const pages = query.data?.pages
  const totalEstimate = pages && pages.length > 0 ? pages[pages.length - 1].totalEstimate : 0

  return {
    keys,
    totalEstimate,
    hasMore: Boolean(query.hasNextPage),
    isLoading: query.isLoading,
    isFetchingNextPage: query.isFetchingNextPage,
    isError: query.isError,
    loadMore: query.fetchNextPage,
    refetch,
  }
}
