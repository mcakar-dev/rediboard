import { describe, expect, it, vi } from 'vitest'
import * as client from './client'
import {
  createStringKey,
  deleteSingleKey,
  executeBulkKeyOperation,
  fetchKeys,
  fetchStringKeyDetail,
  updateStringKey,
} from './keys'
import type { BulkKeyOperationResponse, KeyScanResponse, StringKeyDetailResponse } from './types'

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

  it('givenKeyDetailParamsWithAndWithoutForce_whenFetchStringKeyDetail_thenCallsApiGet', async () => {
    const detail: StringKeyDetailResponse = {
      key: 'user/1:token',
      type: 'string',
      ttl: 120,
      size: 5,
      memoryUsageBytes: 64,
      encoding: 'utf8',
      valueTruncated: false,
      value: 'hello',
    }
    const spy = vi.spyOn(client, 'apiGet').mockResolvedValue(detail)

    await fetchStringKeyDetail({ instanceId: 'local-redis', database: 0, name: 'user/1:token' })
    expect(spy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key?name=user%2F1%3Atoken',
      undefined,
    )

    await fetchStringKeyDetail({
      instanceId: 'local-redis',
      database: 0,
      name: 'user/1:token',
      force: true,
    })
    expect(spy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key?name=user%2F1%3Atoken&force=true',
      undefined,
    )
  })

  it('givenCreateUpdateDeleteAndBulkPayloads_whenCalled_thenInvokesCorrespondingClientMethods', async () => {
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
      requestedCount: 2,
      affectedCount: 2,
    }
    const postSpy = vi.spyOn(client, 'apiPost').mockResolvedValueOnce(detail).mockResolvedValueOnce(bulkResult)
    const putSpy = vi.spyOn(client, 'apiPut').mockResolvedValueOnce(detail)
    const deleteSpy = vi.spyOn(client, 'apiDelete').mockResolvedValueOnce(undefined)

    await createStringKey('local-redis', 1, { key: 'session:1', value: 'val', ttl: 60 })
    expect(postSpy).toHaveBeenCalledWith('/instances/local-redis/databases/1/keys', {
      body: { key: 'session:1', value: 'val', ttl: 60, type: 'string' },
    })

    await updateStringKey('local-redis', 1, 'session:1', { value: 'updated', ttl: 120 })
    expect(putSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/1/key?name=session%3A1',
      { body: { value: 'updated', ttl: 120 } },
    )

    await deleteSingleKey('local-redis', 1, 'session:1')
    expect(deleteSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/1/key?name=session%3A1',
      undefined,
    )

    await executeBulkKeyOperation('local-redis', 1, {
      operation: 'DELETE',
      keys: ['k1', 'k2'],
    })
    expect(postSpy).toHaveBeenCalledWith('/instances/local-redis/databases/1/keys/bulk', {
      body: { operation: 'DELETE', keys: ['k1', 'k2'] },
    })
  })
})
