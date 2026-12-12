import type { ReactNode } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import * as keysApi from '@/api/keys'
import {
  useListKeyDetail,
  useOrderedKeyMutations,
  useZSetKeyDetail,
} from './useOrderedKey'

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

describe('useOrderedKey', () => {
  it('givenPaginatedListPagesAndDisabledState_whenUseListKeyDetail_thenIndexesElementsAndLoadsMore', async () => {
    const spy = vi
      .spyOn(keysApi, 'fetchListKeyDetail')
      .mockResolvedValueOnce({
        key: 'jobs:pending',
        type: 'list',
        ttl: 300,
        length: 3,
        memoryUsageBytes: 128,
        offset: 0,
        limit: 2,
        hasMore: true,
        value: ['job-0', 'job-1'],
      })
      .mockResolvedValueOnce({
        key: 'jobs:pending',
        type: 'list',
        ttl: 299,
        length: 3,
        memoryUsageBytes: 128,
        offset: 2,
        limit: 2,
        hasMore: false,
        value: ['job-2'],
      })

    const { wrapper } = createWrapper()
    const { result: disabledResult } = renderHook(
      () =>
        useListKeyDetail({
          instanceId: null,
          database: 0,
          keyName: null,
        }),
      { wrapper },
    )
    expect(disabledResult.current.elements).toEqual([])
    expect(disabledResult.current.length).toBe(0)
    expect(disabledResult.current.memoryUsageBytes).toBe(0)
    expect(disabledResult.current.ttl).toBeNull()

    const { result } = renderHook(
      () =>
        useListKeyDetail({
          instanceId: 'local-redis',
          database: 0,
          keyName: 'jobs:pending',
          limit: 2,
        }),
      { wrapper },
    )

    await waitFor(() => expect(result.current.isLoading).toBe(false))
    expect(result.current.elements).toEqual([
      { index: 0, value: 'job-0' },
      { index: 1, value: 'job-1' },
    ])
    expect(result.current.length).toBe(3)
    expect(result.current.memoryUsageBytes).toBe(128)
    expect(result.current.ttl).toBe(300)
    expect(result.current.hasMore).toBe(true)

    await act(async () => {
      await result.current.loadMore()
    })

    await waitFor(() => expect(result.current.hasMore).toBe(false))
    expect(result.current.elements).toEqual([
      { index: 0, value: 'job-0' },
      { index: 1, value: 'job-1' },
      { index: 2, value: 'job-2' },
    ])
    expect(spy).toHaveBeenCalledTimes(2)
  })

  it('givenPaginatedZSetPagesAndDisabledState_whenUseZSetKeyDetail_thenMergesScoredMembers', async () => {
    const spy = vi
      .spyOn(keysApi, 'fetchZSetKeyDetail')
      .mockResolvedValueOnce({
        key: 'leaderboard:global',
        type: 'zset',
        ttl: -1,
        size: 2,
        memoryUsageBytes: 160,
        cursor: '14',
        hasMore: true,
        value: [{ member: 'alice', score: 10.5 }],
      })
      .mockResolvedValueOnce({
        key: 'leaderboard:global',
        type: 'zset',
        ttl: -1,
        size: 2,
        memoryUsageBytes: 160,
        cursor: '0',
        hasMore: false,
        value: [
          { member: 'alice', score: 12.0 },
          { member: 'bob', score: 25.0 },
        ],
      })

    const { wrapper } = createWrapper()
    const { result: disabledResult } = renderHook(
      () =>
        useZSetKeyDetail({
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
        useZSetKeyDetail({
          instanceId: 'local-redis',
          database: 0,
          keyName: 'leaderboard:global',
          pattern: '  ',
        }),
      { wrapper },
    )

    await waitFor(() => expect(result.current.isLoading).toBe(false))
    expect(result.current.members).toEqual([{ member: 'alice', score: 10.5 }])
    expect(result.current.size).toBe(2)
    expect(result.current.hasMore).toBe(true)

    await act(async () => {
      await result.current.loadMore()
    })

    await waitFor(() => expect(result.current.hasMore).toBe(false))
    expect(result.current.members).toEqual([
      { member: 'alice', score: 12.0 },
      { member: 'bob', score: 25.0 },
    ])
    expect(spy).toHaveBeenCalledTimes(2)
  })

  it('givenOrderedKeyMutations_whenExecuted_thenCallsApiAndInvalidatesQueries', async () => {
    vi.spyOn(keysApi, 'pushListElements').mockResolvedValueOnce({ key: 'k', affectedCount: 1 })
    vi.spyOn(keysApi, 'updateListElement').mockResolvedValueOnce({ key: 'k', affectedCount: 1 })
    vi.spyOn(keysApi, 'removeListElements').mockResolvedValueOnce(undefined)
    vi.spyOn(keysApi, 'upsertZSetMember').mockResolvedValueOnce({ key: 'k', affectedCount: 1 })
    vi.spyOn(keysApi, 'removeZSetMember').mockResolvedValueOnce(undefined)

    const { queryClient, wrapper } = createWrapper()
    const invalidateSpy = vi.spyOn(queryClient, 'invalidateQueries')

    const { result } = renderHook(
      () => useOrderedKeyMutations('local-redis', 0, 'jobs:pending'),
      { wrapper },
    )

    await act(async () => {
      await result.current.pushListElements.mutateAsync({ position: 'HEAD', values: ['job-0'] })
      await result.current.updateListElement.mutateAsync({ index: 0, value: 'job-updated' })
      await result.current.removeListElement.mutateAsync('job-updated')
      await result.current.upsertZSetMember.mutateAsync({ member: 'alice', score: 99.5 })
      await result.current.removeZSetMember.mutateAsync('alice')
    })

    expect(invalidateSpy).toHaveBeenCalledWith({
      queryKey: ['key-detail', 'local-redis', 0, 'jobs:pending'],
    })
    expect(invalidateSpy).not.toHaveBeenCalledWith({
      queryKey: ['keys', 'local-redis', 0],
    })
  })
})
