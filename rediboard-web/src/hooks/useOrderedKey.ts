import { useMemo } from 'react'
import { useInfiniteQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import {
  DEFAULT_SCAN_COUNT,
  DEFAULT_SCAN_PATTERN,
  INITIAL_LIST_OFFSET,
  INITIAL_SCAN_CURSOR,
  fetchListKeyDetail,
  fetchZSetKeyDetail,
  pushListElements,
  removeListElements,
  removeZSetMember,
  updateListElement,
  upsertZSetMember,
} from '@/api/keys'
import type {
  PushListElementsPayload,
  ScoredMember,
  UpdateListElementPayload,
  UpsertZSetMemberPayload,
} from '@/api/types'

export interface UseListKeyDetailOptions {
  instanceId: string | null
  database: number
  keyName: string | null
  limit?: number
}

export interface ListElementEntry {
  index: number
  value: string
}

export interface UseZSetKeyDetailOptions {
  instanceId: string | null
  database: number
  keyName: string | null
  pattern?: string
  count?: number
}

export function useListKeyDetail({
  instanceId,
  database,
  keyName,
  limit = DEFAULT_SCAN_COUNT,
}: UseListKeyDetailOptions) {
  const query = useInfiniteQuery({
    queryKey: ['key-detail', instanceId, database, keyName, 'list', limit],
    queryFn: ({ pageParam, signal }) =>
      fetchListKeyDetail(
        {
          instanceId: instanceId as string,
          database,
          name: keyName as string,
          offset: pageParam,
          limit,
        },
        { signal },
      ),
    initialPageParam: INITIAL_LIST_OFFSET,
    getNextPageParam: (lastPage) =>
      lastPage.hasMore ? lastPage.offset + lastPage.value.length : undefined,
    enabled: Boolean(instanceId && keyName),
    retry: false,
  })

  const elements = useMemo<ListElementEntry[]>(() => {
    if (!query.data) {
      return []
    }
    const items: ListElementEntry[] = []
    for (const page of query.data.pages) {
      page.value.forEach((value, idx) => {
        items.push({ index: page.offset + idx, value })
      })
    }
    return items
  }, [query.data])

  const pages = query.data?.pages
  const latestPage = pages && pages.length > 0 ? pages[pages.length - 1] : null

  return {
    elements,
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

export function useZSetKeyDetail({
  instanceId,
  database,
  keyName,
  pattern = DEFAULT_SCAN_PATTERN,
  count = DEFAULT_SCAN_COUNT,
}: UseZSetKeyDetailOptions) {
  const normalizedPattern = pattern.trim() || DEFAULT_SCAN_PATTERN

  const query = useInfiniteQuery({
    queryKey: ['key-detail', instanceId, database, keyName, 'zset', normalizedPattern, count],
    queryFn: ({ pageParam, signal }) =>
      fetchZSetKeyDetail(
        {
          instanceId: instanceId as string,
          database,
          name: keyName as string,
          cursor: pageParam,
          count,
          pattern: normalizedPattern,
        },
        { signal },
      ),
    initialPageParam: INITIAL_SCAN_CURSOR,
    getNextPageParam: (lastPage) => (lastPage.hasMore ? lastPage.cursor : undefined),
    enabled: Boolean(instanceId && keyName),
    retry: false,
  })

  const members = useMemo<ScoredMember[]>(() => {
    if (!query.data) {
      return []
    }
    const merged = new Map<string, number>()
    for (const page of query.data.pages) {
      for (const entry of page.value) {
        merged.set(entry.member, entry.score)
      }
    }
    return Array.from(merged.entries(), ([member, score]) => ({ member, score }))
  }, [query.data])

  const pages = query.data?.pages
  const latestPage = pages && pages.length > 0 ? pages[pages.length - 1] : null

  return {
    members,
    size: latestPage ? latestPage.size : 0,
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

export function useOrderedKeyMutations(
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

  const pushElementsMutation = useMutation({
    mutationFn: (payload: PushListElementsPayload) =>
      pushListElements(instanceId, database, keyName, payload),
    onSuccess: invalidateKeyDetail,
  })

  const updateElementMutation = useMutation({
    mutationFn: (payload: UpdateListElementPayload) =>
      updateListElement(instanceId, database, keyName, payload),
    onSuccess: invalidateKeyDetail,
  })

  const removeElementsMutation = useMutation({
    mutationFn: (value: string) => removeListElements(instanceId, database, keyName, value, 1),
    onSuccess: invalidateKeyDetail,
  })

  const upsertMemberMutation = useMutation({
    mutationFn: (payload: UpsertZSetMemberPayload) =>
      upsertZSetMember(instanceId, database, keyName, payload),
    onSuccess: invalidateKeyDetail,
  })

  const removeMemberMutation = useMutation({
    mutationFn: (member: string) => removeZSetMember(instanceId, database, keyName, member),
    onSuccess: invalidateKeyDetail,
  })

  return {
    pushListElements: pushElementsMutation,
    updateListElement: updateElementMutation,
    removeListElement: removeElementsMutation,
    upsertZSetMember: upsertMemberMutation,
    removeZSetMember: removeMemberMutation,
  }
}
