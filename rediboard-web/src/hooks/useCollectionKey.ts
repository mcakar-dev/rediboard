import { useMemo } from 'react'
import { useInfiniteQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import {
  DEFAULT_SCAN_COUNT,
  DEFAULT_SCAN_PATTERN,
  INITIAL_SCAN_CURSOR,
  addSetMembers,
  deleteHashField,
  fetchHashKeyDetail,
  fetchSetKeyDetail,
  removeSetMember,
  upsertHashField,
} from '@/api/keys'
import type { AddSetMembersPayload, UpsertHashFieldPayload } from '@/api/types'

export interface UseCollectionKeyDetailOptions {
  instanceId: string | null
  database: number
  keyName: string | null
  pattern?: string
  count?: number
}

export interface HashFieldEntry {
  field: string
  value: string
}

export function useHashKeyDetail({
  instanceId,
  database,
  keyName,
  pattern = DEFAULT_SCAN_PATTERN,
  count = DEFAULT_SCAN_COUNT,
}: UseCollectionKeyDetailOptions) {
  const normalizedPattern = pattern.trim() || DEFAULT_SCAN_PATTERN

  const query = useInfiniteQuery({
    queryKey: ['key-detail', instanceId, database, keyName, 'hash', normalizedPattern, count],
    queryFn: ({ pageParam, signal }) =>
      fetchHashKeyDetail(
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

  const entries = useMemo<HashFieldEntry[]>(() => {
    if (!query.data) {
      return []
    }
    const merged = new Map<string, string>()
    for (const page of query.data.pages) {
      for (const [field, value] of Object.entries(page.value)) {
        merged.set(field, value)
      }
    }
    return Array.from(merged.entries(), ([field, value]) => ({ field, value }))
  }, [query.data])

  const pages = query.data?.pages
  const latestPage = pages && pages.length > 0 ? pages[pages.length - 1] : null

  return {
    entries,
    fieldCount: latestPage ? latestPage.fieldCount : 0,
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

export function useSetKeyDetail({
  instanceId,
  database,
  keyName,
  pattern = DEFAULT_SCAN_PATTERN,
  count = DEFAULT_SCAN_COUNT,
}: UseCollectionKeyDetailOptions) {
  const normalizedPattern = pattern.trim() || DEFAULT_SCAN_PATTERN

  const query = useInfiniteQuery({
    queryKey: ['key-detail', instanceId, database, keyName, 'set', normalizedPattern, count],
    queryFn: ({ pageParam, signal }) =>
      fetchSetKeyDetail(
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

  const members = useMemo<string[]>(() => {
    if (!query.data) {
      return []
    }
    const seen = new Set<string>()
    for (const page of query.data.pages) {
      for (const member of page.value) {
        seen.add(member)
      }
    }
    return Array.from(seen)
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

export function useCollectionKeyMutations(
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

  const upsertFieldMutation = useMutation({
    mutationFn: (payload: UpsertHashFieldPayload) =>
      upsertHashField(instanceId, database, keyName, payload),
    onSuccess: invalidateKeyDetail,
  })

  const deleteFieldMutation = useMutation({
    mutationFn: (field: string) => deleteHashField(instanceId, database, keyName, field),
    onSuccess: invalidateKeyDetail,
  })

  const addMembersMutation = useMutation({
    mutationFn: (payload: AddSetMembersPayload) =>
      addSetMembers(instanceId, database, keyName, payload),
    onSuccess: invalidateKeyDetail,
  })

  const removeMemberMutation = useMutation({
    mutationFn: (member: string) =>
      removeSetMember(instanceId, database, keyName, member),
    onSuccess: invalidateKeyDetail,
  })

  return {
    upsertHashField: upsertFieldMutation,
    deleteHashField: deleteFieldMutation,
    addSetMembers: addMembersMutation,
    removeSetMember: removeMemberMutation,
  }
}
