import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { describe, expect, it, vi } from 'vitest'
import * as keysApi from '@/api/keys'
import { useKeyScan } from './useKeyScan'

function createWrapper() {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
      },
    },
  })
  return function Wrapper({ children }: { children: ReactNode }) {
    return <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  }
}

describe('useKeyScan', () => {
  it('givenNullInstanceId_whenRendered_thenDoesNotFetchAndReturnsEmptyDefaults', () => {
    const spy = vi.spyOn(keysApi, 'fetchKeys')

    const { result } = renderHook(
      () => useKeyScan({ instanceId: null, database: 0 }),
      { wrapper: createWrapper() },
    )

    expect(spy).not.toHaveBeenCalled()
    expect(result.current.keys).toEqual([])
    expect(result.current.totalEstimate).toBe(0)
    expect(result.current.hasMore).toBe(false)
  })

  it('givenMultiPageScanWithDuplicateKeys_whenLoadMoreCalled_thenDeduplicatesKeysAndUpdatesTotalEstimate', async () => {
    const spy = vi
      .spyOn(keysApi, 'fetchKeys')
      .mockResolvedValueOnce({
        cursor: '17',
        hasMore: true,
        totalEstimate: 100,
        keys: [
          { key: 'user:1', type: 'string', ttl: -1 },
          { key: 'user:2', type: 'hash', ttl: 60 },
        ],
      })
      .mockResolvedValueOnce({
        cursor: '0',
        hasMore: false,
        totalEstimate: 102,
        keys: [
          { key: 'user:2', type: 'hash', ttl: 60 },
          { key: 'user:3', type: 'list', ttl: -1 },
        ],
      })

    const { result } = renderHook(
      () =>
        useKeyScan({
          instanceId: 'local-redis',
          database: 1,
          pattern: '   ',
          excludePattern: ' *:temp ',
          type: 'hash',
          count: 50,
        }),
      { wrapper: createWrapper() },
    )

    await waitFor(() => expect(result.current.isLoading).toBe(false))

    expect(result.current.keys).toEqual([
      { key: 'user:1', type: 'string', ttl: -1 },
      { key: 'user:2', type: 'hash', ttl: 60 },
    ])
    expect(result.current.hasMore).toBe(true)
    expect(result.current.totalEstimate).toBe(100)

    await act(async () => {
      await result.current.loadMore()
    })

    await waitFor(() => expect(result.current.hasMore).toBe(false))

    expect(result.current.keys).toEqual([
      { key: 'user:1', type: 'string', ttl: -1 },
      { key: 'user:2', type: 'hash', ttl: 60 },
      { key: 'user:3', type: 'list', ttl: -1 },
    ])
    expect(result.current.totalEstimate).toBe(102)
    expect(spy).toHaveBeenNthCalledWith(
      1,
      {
        instanceId: 'local-redis',
        database: 1,
        pattern: '*',
        excludePattern: '*:temp',
        type: 'hash',
        cursor: '0',
        count: 50,
      },
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    )
    expect(spy).toHaveBeenNthCalledWith(
      2,
      {
        instanceId: 'local-redis',
        database: 1,
        pattern: '*',
        excludePattern: '*:temp',
        type: 'hash',
        cursor: '17',
        count: 50,
      },
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    )
  })

  it('givenMultiplePagesLoaded_whenRefetchCalled_thenResetsToFirstCursorAndFetchesSinglePage', async () => {
    const spy = vi
      .spyOn(keysApi, 'fetchKeys')
      .mockReset()
      .mockResolvedValueOnce({
        cursor: '17',
        hasMore: true,
        totalEstimate: 10,
        keys: [{ key: 'a', type: 'string', ttl: -1 }],
      })
      .mockResolvedValueOnce({
        cursor: '0',
        hasMore: false,
        totalEstimate: 10,
        keys: [{ key: 'b', type: 'string', ttl: -1 }],
      })
      .mockResolvedValueOnce({
        cursor: '23',
        hasMore: true,
        totalEstimate: 11,
        keys: [{ key: 'c', type: 'string', ttl: -1 }],
      })

    const { result } = renderHook(() => useKeyScan({ instanceId: 'refresh-redis', database: 0 }), {
      wrapper: createWrapper(),
    })
    await waitFor(() => expect(result.current.isLoading).toBe(false))
    await act(async () => {
      await result.current.loadMore()
    })
    await waitFor(() => expect(result.current.keys).toHaveLength(2))

    await act(async () => {
      await result.current.refetch()
    })

    await waitFor(() => expect(result.current.keys).toEqual([{ key: 'c', type: 'string', ttl: -1 }]))
    expect(spy).toHaveBeenCalledTimes(3)
    expect(spy.mock.calls[2][0].cursor).toBe('0')
  })

  it('givenInitialFetchFailureWithUndefinedCache_whenRefetchCalled_thenRecoversWithoutThrowing', async () => {
    const spy = vi
      .spyOn(keysApi, 'fetchKeys')
      .mockReset()
      .mockRejectedValueOnce(new Error('Network error'))
      .mockResolvedValueOnce({
        cursor: '0',
        hasMore: false,
        totalEstimate: 1,
        keys: [{ key: 'recovered:1', type: 'string', ttl: -1 }],
      })

    const { result } = renderHook(() => useKeyScan({ instanceId: 'error-redis', database: 0 }), {
      wrapper: createWrapper(),
    })
    await waitFor(() => expect(result.current.isError).toBe(true))

    await act(async () => {
      await result.current.refetch()
    })

    await waitFor(() =>
      expect(result.current.keys).toEqual([{ key: 'recovered:1', type: 'string', ttl: -1 }]),
    )
    expect(spy).toHaveBeenCalledTimes(2)
  })
})
