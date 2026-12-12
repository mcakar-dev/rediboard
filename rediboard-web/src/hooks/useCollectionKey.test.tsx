import type { ReactNode } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import * as keysApi from '@/api/keys'
import {
  useCollectionKeyMutations,
  useHashKeyDetail,
  useSetKeyDetail,
} from './useCollectionKey'

function createWrapper() {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  })
  return {
    queryClient,
    wrapper: ({ children }: { children: ReactNode }) => (
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    ),
  }
}

describe('useCollectionKey', () => {
  it('givenPaginatedHashKeyPages_whenUseHashKeyDetailLoadsMore_thenMergesEntriesAndMetadata', async () => {
    const spy = vi
      .spyOn(keysApi, 'fetchHashKeyDetail')
      .mockResolvedValueOnce({
        key: 'user:1:profile',
        type: 'hash',
        ttl: 300,
        fieldCount: 2,
        memoryUsageBytes: 128,
        cursor: '19',
        hasMore: true,
        value: { name: 'Alice' },
      })
      .mockResolvedValueOnce({
        key: 'user:1:profile',
        type: 'hash',
        ttl: 299,
        fieldCount: 2,
        memoryUsageBytes: 128,
        cursor: '0',
        hasMore: false,
        value: { email: 'alice@example.com' },
      })

    const { wrapper } = createWrapper()
    const { result } = renderHook(
      () =>
        useHashKeyDetail({
          instanceId: 'local-redis',
          database: 0,
          keyName: 'user:1:profile',
          pattern: '  ',
        }),
      { wrapper },
    )

    await waitFor(() => expect(result.current.isLoading).toBe(false))
    expect(result.current.entries).toEqual([{ field: 'name', value: 'Alice' }])
    expect(result.current.fieldCount).toBe(2)
    expect(result.current.memoryUsageBytes).toBe(128)
    expect(result.current.ttl).toBe(300)
    expect(result.current.hasMore).toBe(true)

    await act(async () => {
      await result.current.loadMore()
    })

    await waitFor(() => expect(result.current.hasMore).toBe(false))
    expect(result.current.entries).toEqual([
      { field: 'name', value: 'Alice' },
      { field: 'email', value: 'alice@example.com' },
    ])
    expect(spy).toHaveBeenCalledTimes(2)
  })

  it('givenPaginatedSetKeyPagesAndDisabledState_whenUseSetKeyDetail_thenDeduplicatesMembersAndHandlesNullKey', async () => {
    const spy = vi
      .spyOn(keysApi, 'fetchSetKeyDetail')
      .mockResolvedValueOnce({
        key: 'user:1:roles',
        type: 'set',
        ttl: -1,
        size: 2,
        memoryUsageBytes: 96,
        cursor: '11',
        hasMore: true,
        value: ['ADMIN'],
      })
      .mockResolvedValueOnce({
        key: 'user:1:roles',
        type: 'set',
        ttl: -1,
        size: 2,
        memoryUsageBytes: 96,
        cursor: '0',
        hasMore: false,
        value: ['ADMIN', 'USER'],
      })

    const { wrapper } = createWrapper()
    const { result: disabledResult } = renderHook(
      () =>
        useSetKeyDetail({
          instanceId: null,
          database: 0,
          keyName: null,
        }),
      { wrapper },
    )
    expect(disabledResult.current.members).toEqual([])
    expect(disabledResult.current.size).toBe(0)
    expect(disabledResult.current.memoryUsageBytes).toBe(0)
    expect(disabledResult.current.ttl).toBeNull()

    const { result } = renderHook(
      () =>
        useSetKeyDetail({
          instanceId: 'local-redis',
          database: 0,
          keyName: 'user:1:roles',
          pattern: '  ',
        }),
      { wrapper },
    )

    await waitFor(() => expect(result.current.isLoading).toBe(false))
    expect(result.current.members).toEqual(['ADMIN'])
    expect(result.current.size).toBe(2)
    expect(result.current.hasMore).toBe(true)

    await act(async () => {
      await result.current.loadMore()
    })

    await waitFor(() => expect(result.current.hasMore).toBe(false))
    expect(result.current.members).toEqual(['ADMIN', 'USER'])
    expect(spy).toHaveBeenCalledTimes(2)
  })

  it('givenCollectionKeyMutations_whenExecuted_thenCallsApiAndInvalidatesQueries', async () => {
    vi.spyOn(keysApi, 'upsertHashField').mockResolvedValueOnce({ key: 'k', affectedCount: 1 })
    vi.spyOn(keysApi, 'deleteHashField').mockResolvedValueOnce(undefined)
    vi.spyOn(keysApi, 'addSetMembers').mockResolvedValueOnce({ key: 'k', affectedCount: 1 })
    vi.spyOn(keysApi, 'removeSetMember').mockResolvedValueOnce(undefined)

    const { queryClient, wrapper } = createWrapper()
    const invalidateSpy = vi.spyOn(queryClient, 'invalidateQueries')

    const { result } = renderHook(
      () => useCollectionKeyMutations('local-redis', 0, 'user:1:profile'),
      { wrapper },
    )

    await act(async () => {
      await result.current.upsertHashField.mutateAsync({ field: 'name', value: 'Alice' })
      await result.current.deleteHashField.mutateAsync('name')
      await result.current.addSetMembers.mutateAsync({ members: ['ADMIN'] })
      await result.current.removeSetMember.mutateAsync('ADMIN')
    })

    expect(invalidateSpy).toHaveBeenCalledWith({
      queryKey: ['key-detail', 'local-redis', 0, 'user:1:profile'],
    })
    expect(invalidateSpy).not.toHaveBeenCalledWith({
      queryKey: ['keys', 'local-redis', 0],
    })
  })
})
