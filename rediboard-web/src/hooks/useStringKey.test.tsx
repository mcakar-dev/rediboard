import type { InfiniteData } from '@tanstack/react-query'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as keysApi from '@/api/keys'
import type {
  BulkKeyOperationResponse,
  KeyScanResponse,
  StringKeyDetailResponse,
} from '@/api/types'
import { useKeyMutations, useStringKeyDetail } from './useStringKey'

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

describe('useStringKey hooks', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('givenValidInstanceAndKeyName_whenUseStringKeyDetailCalled_thenFetchesKeyDetail', async () => {
    const detail: StringKeyDetailResponse = {
      key: 'session:1',
      type: 'string',
      ttl: 120,
      size: 5,
      memoryUsageBytes: 64,
      encoding: 'utf8',
      valueTruncated: false,
      value: 'hello',
    }
    const spy = vi.spyOn(keysApi, 'fetchStringKeyDetail').mockResolvedValueOnce(detail)
    const { wrapper } = createWrapper()

    const { result } = renderHook(
      () =>
        useStringKeyDetail({
          instanceId: 'local-redis',
          database: 0,
          keyName: 'session:1',
        }),
      { wrapper },
    )

    await waitFor(() => expect(result.current.isSuccess).toBe(true))
    expect(result.current.data).toEqual(detail)
    expect(spy).toHaveBeenCalledWith(
      { instanceId: 'local-redis', database: 0, name: 'session:1', force: false },
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    )
  })

  it('givenNullInstanceOrKeyName_whenUseStringKeyDetailCalled_thenRemainsDisabled', () => {
    const spy = vi.spyOn(keysApi, 'fetchStringKeyDetail')
    const { wrapper } = createWrapper()

    const { result } = renderHook(
      () =>
        useStringKeyDetail({
          instanceId: null,
          database: 0,
          keyName: null,
        }),
      { wrapper },
    )

    expect(result.current.fetchStatus).toBe('idle')
    expect(spy).not.toHaveBeenCalled()
  })

  it('givenMutations_whenExecuted_thenCallsApiAndInvalidatesQueries', async () => {
    const detail: StringKeyDetailResponse = {
      key: 'session:1',
      type: 'string',
      ttl: 60,
      size: 3,
      memoryUsageBytes: 48,
      encoding: 'utf8',
      valueTruncated: false,
      value: 'val',
    }
    const bulkResult: BulkKeyOperationResponse = {
      operation: 'DELETE',
      requestedCount: 1,
      affectedCount: 1,
    }
    vi.spyOn(keysApi, 'createStringKey').mockResolvedValueOnce(detail)
    vi.spyOn(keysApi, 'updateStringKey').mockResolvedValueOnce(detail)
    vi.spyOn(keysApi, 'deleteSingleKey').mockResolvedValueOnce(undefined)
    vi.spyOn(keysApi, 'executeBulkKeyOperation').mockResolvedValueOnce(bulkResult)

    const { queryClient, wrapper } = createWrapper()
    queryClient.setQueryData<InfiniteData<KeyScanResponse, string>>(
      ['keys', 'local-redis', 2, '*', null, null, 100],
      {
        pages: [
          {
            cursor: '0',
            hasMore: false,
            totalEstimate: 2,
            keys: [
              { key: 'session:1', type: 'string', ttl: -1 },
              { key: 'other:key', type: 'string', ttl: 10 },
            ],
          },
        ],
        pageParams: ['0'],
      },
    )
    void queryClient.prefetchInfiniteQuery({
      queryKey: ['keys', 'local-redis', 2, 'pending', null, null, 100],
      initialPageParam: '0',
      queryFn: () => new Promise<never>(() => {}),
    })
    const invalidateSpy = vi.spyOn(queryClient, 'invalidateQueries')
    const removeSpy = vi.spyOn(queryClient, 'removeQueries')

    const { result } = renderHook(() => useKeyMutations('local-redis', 2), { wrapper })

    await act(async () => {
      await result.current.createKey.mutateAsync({ key: 'session:1', value: 'val', ttl: 60 })
      invalidateSpy.mockClear()
      await result.current.updateKey.mutateAsync({
        name: 'session:1',
        payload: { value: 'updated' },
      })
    })

    const patchedScan = queryClient.getQueryData<InfiniteData<KeyScanResponse, string>>([
      'keys',
      'local-redis',
      2,
      '*',
      null,
      null,
      100,
    ])
    expect(patchedScan?.pages[0]?.keys).toEqual([
      { key: 'session:1', type: 'string', ttl: 60 },
      { key: 'other:key', type: 'string', ttl: 10 },
    ])
    expect(invalidateSpy).toHaveBeenCalledTimes(1)
    expect(invalidateSpy).toHaveBeenCalledWith({
      queryKey: ['key-detail', 'local-redis', 2, 'session:1'],
    })

    await act(async () => {
      await result.current.deleteKey.mutateAsync('session:1')
      await result.current.bulkOperation.mutateAsync({
        operation: 'DELETE',
        keys: ['session:1'],
      })
    })

    expect(invalidateSpy).toHaveBeenCalledWith({ queryKey: ['keys', 'local-redis', 2] })
    expect(invalidateSpy).toHaveBeenCalledWith({
      queryKey: ['key-detail', 'local-redis', 2],
    })
    expect(removeSpy).toHaveBeenCalledWith({
      queryKey: ['key-detail', 'local-redis', 2, 'session:1'],
    })
  })
})
