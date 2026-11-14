import { describe, expect, it, vi } from 'vitest'
import * as client from './client'
import {
  addSetMembers,
  addStreamEntry,
  createStringKey,
  deleteHashField,
  deleteSingleKey,
  deleteStreamEntry,
  executeBulkKeyOperation,
  fetchHashKeyDetail,
  fetchKeys,
  fetchListKeyDetail,
  fetchSetKeyDetail,
  fetchStreamKeyDetail,
  fetchStringKeyDetail,
  fetchZSetKeyDetail,
  pushListElements,
  removeListElements,
  removeSetMember,
  removeZSetMember,
  updateListElement,
  updateStringKey,
  upsertHashField,
  upsertZSetMember,
} from './keys'
import type {
  BulkKeyOperationResponse,
  CollectionMutationResponse,
  HashKeyDetailResponse,
  KeyScanResponse,
  ListKeyDetailResponse,
  SetKeyDetailResponse,
  StreamEntryCreatedResponse,
  StreamKeyDetailResponse,
  StringKeyDetailResponse,
  ZSetKeyDetailResponse,
} from './types'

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
        excludePattern: '*:temp',
        type: 'hash',
        cursor: '12',
        count: 50,
      },
      { signal: controller.signal },
    )

    expect(spy).toHaveBeenCalledWith(
      '/instances/redis%2Fmain/databases/3/keys?pattern=user%3A*&excludePattern=*%3Atemp&type=hash&cursor=12&count=50',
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

  it('givenHashAndSetScanParams_whenFetchHashAndSetKeyDetail_thenCallsApiGetWithEncodedParams', async () => {
    const hashDetail: HashKeyDetailResponse = {
      key: 'user:1:profile',
      type: 'hash',
      ttl: -1,
      fieldCount: 1,
      memoryUsageBytes: 128,
      cursor: '0',
      hasMore: false,
      value: { name: 'Alice' },
    }
    const setDetail: SetKeyDetailResponse = {
      key: 'user:1:roles',
      type: 'set',
      ttl: -1,
      size: 1,
      memoryUsageBytes: 96,
      cursor: '0',
      hasMore: false,
      value: ['ADMIN'],
    }
    const spy = vi.spyOn(client, 'apiGet').mockResolvedValueOnce(hashDetail).mockResolvedValueOnce(setDetail)

    await fetchHashKeyDetail({ instanceId: 'local-redis', database: 0, name: 'user:1:profile' })
    expect(spy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key?name=user%3A1%3Aprofile&cursor=0&count=100&pattern=*',
      undefined,
    )

    await fetchSetKeyDetail({
      instanceId: 'local-redis',
      database: 0,
      name: 'user:1:roles',
      cursor: '15',
      count: 25,
      pattern: 'ADM*',
    })
    expect(spy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key?name=user%3A1%3Aroles&cursor=15&count=25&pattern=ADM*',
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
    const mutationResult: CollectionMutationResponse = {
      key: 'user:1',
      affectedCount: 1,
    }
    const postSpy = vi
      .spyOn(client, 'apiPost')
      .mockResolvedValueOnce(detail)
      .mockResolvedValueOnce(bulkResult)
      .mockResolvedValueOnce(mutationResult)
    const putSpy = vi
      .spyOn(client, 'apiPut')
      .mockResolvedValueOnce(detail)
      .mockResolvedValueOnce(mutationResult)
    const deleteSpy = vi.spyOn(client, 'apiDelete').mockResolvedValue(undefined)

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

    await upsertHashField('local-redis', 1, 'user:1:profile', { field: 'email', value: 'a@b.com' })
    expect(putSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/1/key/hash/fields?name=user%3A1%3Aprofile',
      { body: { field: 'email', value: 'a@b.com' } },
    )

    await deleteHashField('local-redis', 1, 'user:1:profile', 'email')
    expect(deleteSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/1/key/hash/fields?name=user%3A1%3Aprofile&field=email',
      undefined,
    )

    await addSetMembers('local-redis', 1, 'user:1:roles', { members: ['ADMIN'] })
    expect(postSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/1/key/set/members?name=user%3A1%3Aroles',
      { body: { members: ['ADMIN'] } },
    )

    await removeSetMember('local-redis', 1, 'user:1:roles', 'ADMIN')
    expect(deleteSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/1/key/set/members?name=user%3A1%3Aroles&member=ADMIN',
      undefined,
    )
  })

  it('givenListAndZSetDetailAndMutationPayloads_whenCalled_thenInvokesCorrespondingClientMethods', async () => {
    const listDetail: ListKeyDetailResponse = {
      key: 'jobs:pending',
      type: 'list',
      ttl: -1,
      length: 2,
      memoryUsageBytes: 128,
      offset: 0,
      limit: 100,
      hasMore: false,
      value: ['job-1', 'job-2'],
    }
    const zSetDetail: ZSetKeyDetailResponse = {
      key: 'leaderboard:global',
      type: 'zset',
      ttl: -1,
      size: 1,
      memoryUsageBytes: 160,
      cursor: '0',
      hasMore: false,
      value: [{ member: 'alice', score: 99.5 }],
    }
    const mutationResult: CollectionMutationResponse = {
      key: 'jobs:pending',
      affectedCount: 1,
    }

    const getSpy = vi
      .spyOn(client, 'apiGet')
      .mockResolvedValueOnce(listDetail)
      .mockResolvedValueOnce(listDetail)
      .mockResolvedValueOnce(zSetDetail)
    const postSpy = vi.spyOn(client, 'apiPost').mockResolvedValueOnce(mutationResult)
    const putSpy = vi
      .spyOn(client, 'apiPut')
      .mockResolvedValueOnce(mutationResult)
      .mockResolvedValueOnce(mutationResult)
    const deleteSpy = vi.spyOn(client, 'apiDelete').mockResolvedValue(undefined)

    await fetchListKeyDetail({ instanceId: 'local-redis', database: 0, name: 'jobs:pending' })
    expect(getSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key?name=jobs%3Apending&offset=0&limit=100',
      undefined,
    )

    await fetchListKeyDetail({
      instanceId: 'local-redis',
      database: 0,
      name: 'jobs:pending',
      offset: 50,
      limit: 25,
    })
    expect(getSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key?name=jobs%3Apending&offset=50&limit=25',
      undefined,
    )

    await fetchZSetKeyDetail({
      instanceId: 'local-redis',
      database: 0,
      name: 'leaderboard:global',
      cursor: '10',
      count: 50,
      pattern: 'a*',
    })
    expect(getSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key?name=leaderboard%3Aglobal&cursor=10&count=50&pattern=a*',
      undefined,
    )

    await pushListElements('local-redis', 0, 'jobs:pending', {
      position: 'HEAD',
      values: ['job-0'],
    })
    expect(postSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key/list/elements?name=jobs%3Apending',
      { body: { position: 'HEAD', values: ['job-0'] } },
    )

    await updateListElement('local-redis', 0, 'jobs:pending', {
      index: 0,
      value: 'job-updated',
    })
    expect(putSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key/list/elements?name=jobs%3Apending',
      { body: { index: 0, value: 'job-updated' } },
    )

    await removeListElements('local-redis', 0, 'jobs:pending', 'job-1')
    expect(deleteSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key/list/elements?name=jobs%3Apending&value=job-1&count=1',
      undefined,
    )

    await upsertZSetMember('local-redis', 0, 'leaderboard:global', {
      member: 'alice',
      score: 120.5,
    })
    expect(putSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key/zset/members?name=leaderboard%3Aglobal',
      { body: { member: 'alice', score: 120.5 } },
    )

    await removeZSetMember('local-redis', 0, 'leaderboard:global', 'alice')
    expect(deleteSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key/zset/members?name=leaderboard%3Aglobal&member=alice',
      undefined,
    )
  })

  it('givenStreamDetailAndMutationPayloads_whenCalled_thenInvokesCorrespondingClientMethods', async () => {
    const streamDetail: StreamKeyDetailResponse = {
      key: 'events:orders',
      type: 'stream',
      ttl: -1,
      length: 1,
      memoryUsageBytes: 256,
      start: '-',
      end: '+',
      nextId: null,
      hasMore: false,
      value: [{ id: '1700000000000-0', fields: { orderId: '101' } }],
    }
    const createdResponse: StreamEntryCreatedResponse = {
      key: 'events:orders',
      entryId: '1700000000000-0',
    }

    const getSpy = vi
      .spyOn(client, 'apiGet')
      .mockResolvedValueOnce(streamDetail)
      .mockResolvedValueOnce(streamDetail)
    const postSpy = vi.spyOn(client, 'apiPost').mockResolvedValueOnce(createdResponse)
    const deleteSpy = vi.spyOn(client, 'apiDelete').mockResolvedValueOnce(undefined)

    await fetchStreamKeyDetail({ instanceId: 'local-redis', database: 0, name: 'events:orders' })
    expect(getSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key?name=events%3Aorders&start=-&end=%2B&count=100',
      undefined,
    )

    await fetchStreamKeyDetail({
      instanceId: 'local-redis',
      database: 0,
      name: 'events:orders',
      start: '1700000000000-0',
      end: '1700000009999-0',
      count: 25,
    })
    expect(getSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key?name=events%3Aorders&start=1700000000000-0&end=1700000009999-0&count=25',
      undefined,
    )

    await addStreamEntry('local-redis', 0, 'events:orders', {
      id: '*',
      fields: { orderId: '101' },
    })
    expect(postSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key/stream/entries?name=events%3Aorders',
      { body: { id: '*', fields: { orderId: '101' } } },
    )

    await deleteStreamEntry('local-redis', 0, 'events:orders', '1700000000000-0')
    expect(deleteSpy).toHaveBeenCalledWith(
      '/instances/local-redis/databases/0/key/stream/entries?name=events%3Aorders&id=1700000000000-0',
      undefined,
    )
  })
})
