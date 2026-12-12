import type { ReactNode } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as monitoringApi from '@/api/monitoring'
import type { MetricsSnapshot, RedisInfoResponse } from '@/api/types'
import {
  INITIAL_RECONNECT_DELAY_MS,
  MAX_METRICS_HISTORY,
  MAX_RECONNECT_ATTEMPTS,
  useInstanceInfo,
  useInstanceMetricsStream,
} from './useMonitoring'

class MockWebSocket {
  static instances: MockWebSocket[] = []
  readonly url: string
  onopen: (() => void) | null = null
  onmessage: ((event: MessageEvent) => void) | null = null
  onerror: (() => void) | null = null
  onclose: (() => void) | null = null
  closed = false

  constructor(url: string) {
    this.url = url
    MockWebSocket.instances.push(this)
  }

  close() {
    this.closed = true
  }
}

function createWrapper() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  })
  return function Wrapper({ children }: { children: ReactNode }) {
    return <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  }
}

function createSnapshot(index: number): MetricsSnapshot {
  return {
    timestamp: `2026-11-04T19:00:${String(index).padStart(2, '0')}Z`,
    uptimeSeconds: 100 + index,
    connectedClients: 10,
    usedMemory: 1024 * index,
    usedMemoryHuman: `${index}K`,
    opsPerSec: 50 + index,
    hitRate: 0.95,
    totalKeys: 200 + index,
    keyspace: { db0: { keys: 200 + index, expires: 10, avgTtl: 1000 } },
  }
}

describe('useMonitoring hooks', () => {
  const originalWebSocket = globalThis.WebSocket

  beforeEach(() => {
    MockWebSocket.instances = []
    vi.stubGlobal('WebSocket', MockWebSocket)
  })

  afterEach(() => {
    vi.useRealTimers()
    vi.stubGlobal('WebSocket', originalWebSocket)
    vi.restoreAllMocks()
  })

  it('givenInstanceId_whenUseInstanceInfo_thenFetchesRedisInfoWhenEnabled', async () => {
    const mockInfo: RedisInfoResponse = {
      instanceId: 'local-redis',
      timestamp: '2026-11-04T19:00:00Z',
      version: '7.2.4',
      mode: 'standalone',
      os: 'Linux',
      uptimeSeconds: 100,
      connectedClients: 5,
      usedMemory: 2048,
      usedMemoryHuman: '2.00K',
      usedMemoryPeak: 4096,
      maxMemory: 0,
      maxMemoryHuman: '0B',
      maxMemoryPolicy: 'noeviction',
      opsPerSec: 12,
      keyspaceHits: 80,
      keyspaceMisses: 20,
      hitRate: 0.8,
      totalKeys: 10,
      keyspace: { db0: { keys: 10, expires: 2, avgTtl: 500 } },
      sections: {},
    }
    const fetchSpy = vi.spyOn(monitoringApi, 'fetchInstanceInfo').mockResolvedValue(mockInfo)

    const { result: disabledResult } = renderHook(() => useInstanceInfo(null), {
      wrapper: createWrapper(),
    })
    expect(disabledResult.current.fetchStatus).toBe('idle')

    const { result } = renderHook(() => useInstanceInfo('local-redis'), {
      wrapper: createWrapper(),
    })

    await waitFor(() => expect(result.current.isSuccess).toBe(true))
    expect(result.current.data).toEqual(mockInfo)
    expect(fetchSpy).toHaveBeenCalledWith('local-redis', 'all', expect.any(Object))
  })

  it('givenActiveInstance_whenUseInstanceMetricsStream_thenStreamsSnapshotsCapsHistoryAndHandlesDisconnect', () => {
    const { result, rerender, unmount } = renderHook(
      ({ instanceId }: { instanceId: string | null }) => useInstanceMetricsStream(instanceId),
      { initialProps: { instanceId: null as string | null } },
    )

    expect(result.current.status).toBe('IDLE')
    expect(result.current.history).toEqual([])
    expect(result.current.latestSnapshot).toBeNull()

    rerender({ instanceId: 'local-redis' })
    expect(result.current.status).toBe('CONNECTING')
    expect(MockWebSocket.instances).toHaveLength(1)
    const socket = MockWebSocket.instances[0]

    act(() => {
      socket.onopen?.()
    })
    expect(result.current.status).toBe('LIVE')

    act(() => {
      socket.onmessage?.({ data: 12345 } as unknown as MessageEvent)
      socket.onmessage?.({ data: 'not-json' } as MessageEvent)
      socket.onmessage?.({ data: JSON.stringify(null) } as MessageEvent)
      socket.onmessage?.({ data: JSON.stringify({ invalid: true }) } as MessageEvent)
      socket.onmessage?.({
        data: JSON.stringify({ ...createSnapshot(1), keyspace: [] }),
      } as MessageEvent)
      socket.onmessage?.({
        data: JSON.stringify({ ...createSnapshot(1), keyspace: { db0: null } }),
      } as MessageEvent)
      socket.onmessage?.({
        data: JSON.stringify({ ...createSnapshot(1), keyspace: { db0: { keys: 'bad' } } }),
      } as MessageEvent)
    })
    expect(result.current.history).toHaveLength(0)

    act(() => {
      for (let index = 1; index <= MAX_METRICS_HISTORY + 5; index += 1) {
        socket.onmessage?.({ data: JSON.stringify(createSnapshot(index)) } as MessageEvent)
      }
    })

    expect(result.current.history).toHaveLength(MAX_METRICS_HISTORY)
    expect(result.current.latestSnapshot?.opsPerSec).toBe(50 + MAX_METRICS_HISTORY + 5)

    act(() => {
      socket.onerror?.()
    })
    expect(result.current.status).toBe('ERROR')

    rerender({ instanceId: 'secondary-redis' })
    expect(socket.closed).toBe(true)
    const secondSocket = MockWebSocket.instances[1]

    act(() => {
      socket.onopen?.()
      socket.onmessage?.({ data: JSON.stringify(createSnapshot(99)) } as MessageEvent)
      socket.onclose?.()
    })

    act(() => {
      secondSocket.onopen?.()
      secondSocket.onmessage?.({ data: JSON.stringify(createSnapshot(1)) } as MessageEvent)
      secondSocket.onclose?.()
    })
    expect(result.current.status).toBe('ERROR')
    expect(result.current.history).toHaveLength(1)

    unmount()
    expect(secondSocket.closed).toBe(true)
  })

  it('givenDisconnects_whenStreamErrors_thenReconnectsWithExponentialBackoffResetsOnOpenAndStopsAtMaxAttempts', () => {
    vi.useFakeTimers()
    const { result, unmount } = renderHook(() => useInstanceMetricsStream('local-redis'))

    expect(MockWebSocket.instances).toHaveLength(1)
    act(() => {
      MockWebSocket.instances[0]!.onclose?.()
    })
    expect(result.current.status).toBe('ERROR')

    act(() => {
      vi.advanceTimersByTime(INITIAL_RECONNECT_DELAY_MS - 1)
    })
    expect(MockWebSocket.instances).toHaveLength(1)

    act(() => {
      vi.advanceTimersByTime(1)
    })
    expect(MockWebSocket.instances).toHaveLength(2)
    expect(MockWebSocket.instances[0]!.closed).toBe(true)

    act(() => {
      MockWebSocket.instances[0]!.onopen?.()
      MockWebSocket.instances[0]!.onmessage?.({
        data: JSON.stringify(createSnapshot(42)),
      } as MessageEvent)
      MockWebSocket.instances[0]!.onclose?.()
    })
    expect(result.current.history).toHaveLength(0)

    act(() => {
      MockWebSocket.instances[1]!.onopen?.()
    })
    expect(result.current.status).toBe('LIVE')

    for (let attempt = 0; attempt < MAX_RECONNECT_ATTEMPTS; attempt += 1) {
      const current = MockWebSocket.instances[MockWebSocket.instances.length - 1]!
      act(() => {
        current.onclose?.()
      })
      const expectedDelay = INITIAL_RECONNECT_DELAY_MS * 2 ** attempt
      act(() => {
        vi.advanceTimersByTime(expectedDelay)
      })
    }
    const socketsAfterMax = MockWebSocket.instances.length
    act(() => {
      MockWebSocket.instances[socketsAfterMax - 1]!.onclose?.()
      vi.advanceTimersByTime(60_000)
    })
    expect(MockWebSocket.instances).toHaveLength(socketsAfterMax)

    unmount()
  })

  it('givenWebSocketConstructorThrows_whenConnectRuns_thenTransitionsToErrorAndRetriesWithBackoff', () => {
    vi.useFakeTimers()
    let shouldThrow = true
    class FlakyWebSocket extends MockWebSocket {
      constructor(url: string) {
        super(url)
        if (shouldThrow) {
          MockWebSocket.instances.pop()
          throw new Error('SecurityError')
        }
      }
    }
    vi.stubGlobal('WebSocket', FlakyWebSocket)

    const { result, unmount } = renderHook(() => useInstanceMetricsStream('local-redis'))

    expect(result.current.status).toBe('ERROR')
    expect(MockWebSocket.instances).toHaveLength(0)

    shouldThrow = false
    act(() => {
      vi.advanceTimersByTime(INITIAL_RECONNECT_DELAY_MS)
    })

    expect(MockWebSocket.instances).toHaveLength(1)
    unmount()
  })
})
