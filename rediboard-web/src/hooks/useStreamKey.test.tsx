import type { ReactNode } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import * as keysApi from '@/api/keys'
import { useStreamKeyDetail, useStreamKeyMutations } from './useStreamKey'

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

describe('useStreamKey', () => {
  it('givenPaginatedStreamPagesAndDisabledState_whenUseStreamKeyDetail_thenMergesEntriesAndLoadsMore', async () => {
    const spy = vi
      .spyOn(keysApi, 'fetchStreamKeyDetail')
      .mockResolvedValueOnce({
        key: 'events:orders',
        type: 'stream',
        ttl: -1,
        length: 2,
        memoryUsageBytes: 256,
        start: '-',
        end: '+',
        nextId: '1700000000002-0',
        hasMore: true,
        value: [{ id: '1700000000001-0', fields: { orderId: '1' } }],
      })
      .mockResolvedValueOnce({
        key: 'events:orders',
        type: 'stream',
        ttl: -1,
        length: 2,
        memoryUsageBytes: 256,
        start: '1700000000002-0',
        end: '+',
        nextId: null,
        hasMore: false,
        value: [{ id: '1700000000002-0', fields: { orderId: '2' } }],
      })

    const { wrapper } = createWrapper()
    const { result: disabledResult } = renderHook(
      () =>
        useStreamKeyDetail({
          instanceId: null,
          database: 0,
          keyName: null,
        }),
      { wrapper },
    )
    expect(disabledResult.current.entries).toEqual([])
    expect(disabledResult.current.length).toBe(0)
    expect(disabledResult.current.memoryUsageBytes).toBe(0)
    expect(disabledResult.current.ttl).toBeNull()

    const { result } = renderHook(
      () =>
        useStreamKeyDetail({
          instanceId: 'local-redis',
          database: 0,
          keyName: 'events:orders',
          start: '  ',
          end: '  ',
        }),
      { wrapper },
    )

    await waitFor(() => expect(result.current.isLoading).toBe(false))
    expect(result.current.entries).toEqual([
      { id: '1700000000001-0', fields: { orderId: '1' } },
    ])
    expect(result.current.length).toBe(2)
    expect(result.current.memoryUsageBytes).toBe(256)
    expect(result.current.ttl).toBe(-1)
    expect(result.current.hasMore).toBe(true)

    await act(async () => {
      await result.current.loadMore()
    })

    await waitFor(() => expect(result.current.hasMore).toBe(false))
    expect(result.current.entries).toEqual([
      { id: '1700000000001-0', fields: { orderId: '1' } },
      { id: '1700000000002-0', fields: { orderId: '2' } },
    ])
    expect(spy).toHaveBeenCalledTimes(2)
  })

  it('givenStreamKeyMutations_whenExecuted_thenCallsApiAndInvalidatesQueries', async () => {
    vi.spyOn(keysApi, 'addStreamEntry').mockResolvedValueOnce({
      key: 'events:orders',
      entryId: '1700000000001-0',
    })
    vi.spyOn(keysApi, 'deleteStreamEntry').mockResolvedValueOnce(undefined)

    const { queryClient, wrapper } = createWrapper()
    const invalidateSpy = vi.spyOn(queryClient, 'invalidateQueries')

    const { result } = renderHook(
      () => useStreamKeyMutations('local-redis', 0, 'events:orders'),
      { wrapper },
    )

    await act(async () => {
      await result.current.addStreamEntry.mutateAsync({
        id: '*',
        fields: { event: 'created' },
      })
      await result.current.deleteStreamEntry.mutateAsync('1700000000001-0')
    })

    expect(invalidateSpy).toHaveBeenCalledWith({
      queryKey: ['key-detail', 'local-redis', 0, 'events:orders'],
    })
    expect(invalidateSpy).not.toHaveBeenCalledWith({
      queryKey: ['keys', 'local-redis', 0],
    })
  })
})
