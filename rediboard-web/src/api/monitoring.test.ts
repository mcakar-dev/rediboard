import { describe, expect, it, vi } from 'vitest'
import * as client from './client'
import { buildMetricsWebSocketUrl, fetchInstanceInfo } from './monitoring'
import type { RedisInfoResponse } from './types'

describe('monitoring api', () => {
  it('givenInstanceIdAndSection_whenFetchInstanceInfo_thenCallsApiGetWithEncodedPathAndQuery', async () => {
    const mockInfo: RedisInfoResponse = {
      instanceId: 'localhost-6379-0',
      timestamp: '2026-11-04T19:00:00Z',
      version: '7.2.4',
      mode: 'standalone',
      os: 'Linux',
      uptimeSeconds: 3600,
      connectedClients: 12,
      usedMemory: 1048576,
      usedMemoryHuman: '1.00M',
      usedMemoryPeak: 2097152,
      maxMemory: 0,
      maxMemoryHuman: '0B',
      maxMemoryPolicy: 'noeviction',
      opsPerSec: 150,
      keyspaceHits: 90,
      keyspaceMisses: 10,
      hitRate: 0.9,
      totalKeys: 500,
      keyspace: { db0: { keys: 500, expires: 50, avgTtl: 1000 } },
      sections: { server: { redis_version: '7.2.4' } },
    }
    const apiGetSpy = vi.spyOn(client, 'apiGet').mockResolvedValue(mockInfo)

    const result = await fetchInstanceInfo('localhost-6379-0')
    expect(result).toEqual(mockInfo)
    expect(apiGetSpy).toHaveBeenCalledWith('/instances/localhost-6379-0/info?section=all', undefined)

    await fetchInstanceInfo('instance/with-slash', 'memory')
    expect(apiGetSpy).toHaveBeenCalledWith(
      '/instances/instance%2Fwith-slash/info?section=memory',
      undefined,
    )

    apiGetSpy.mockRestore()
  })

  it('givenHttpAndHttpsOrigins_whenBuildMetricsWebSocketUrl_thenReturnsWsOrWssUrl', () => {
    expect(
      buildMetricsWebSocketUrl('localhost-6379-0', {
        protocol: 'http:',
        host: 'localhost:5173',
      }),
    ).toBe('ws://localhost:5173/ws/instances/localhost-6379-0/metrics')

    expect(
      buildMetricsWebSocketUrl('prod-redis', {
        protocol: 'https:',
        host: 'rediboard.internal',
      }),
    ).toBe('wss://rediboard.internal/ws/instances/prod-redis/metrics')

    expect(buildMetricsWebSocketUrl('local-redis')).toContain(
      '/ws/instances/local-redis/metrics',
    )
  })
})
