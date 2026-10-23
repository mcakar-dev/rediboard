import { describe, expect, it, vi } from 'vitest'
import * as client from './client'
import { fetchKeys } from './keys'
import type { KeyScanResponse } from './types'

describe('keys API', () => {
  it('givenMinimalParams_whenFetchKeys_thenCallsApiGetWithDefaultQueryParams', async () => {
    const mockResponse: KeyScanResponse = {
      cursor: '0',
      hasMore: false,
      totalEstimate: 1,
      keys: [{ key: 'user:1', type: 'string', ttl: -1 }],
    }
    const expectedResponse: KeyScanResponse = {
      cursor: '0',
      hasMore: false,
      totalEstimate: 1,
      keys: [{ key: 'user:1', type: 'string', ttl: -1 }],
    }
    const spy = vi.spyOn(client, 'apiGet').mockResolvedValueOnce(mockResponse)

    const result = await fetchKeys({ instanceId: 'local-redis', database: 0 })

    expect(result).toEqual(expectedResponse)
    expect(spy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/keys?pattern=*&cursor=0&count=100',
      undefined,
    )
  })

  it('givenAllFilterParamsAndAbortSignal_whenFetchKeys_thenEncodesQueryAndForwardsOptions', async () => {
    const mockResponse: KeyScanResponse = {
      cursor: '24',
      hasMore: true,
      totalEstimate: 500,
      keys: [{ key: 'user:101:profile', type: 'hash', ttl: 3600 }],
    }
    const spy = vi.spyOn(client, 'apiGet').mockResolvedValueOnce(mockResponse)
    const controller = new AbortController()

    await fetchKeys(
      {
        instanceId: 'redis/main',
        database: 3,
        pattern: 'user:*',
        type: 'hash',
        cursor: '12',
        count: 50,
      },
      { signal: controller.signal },
    )

    expect(spy).toHaveBeenCalledWith(
      '/instances/redis%2Fmain/databases/3/keys?pattern=user%3A*&type=hash&cursor=12&count=50',
      { signal: controller.signal },
    )
  })
})
