import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiDelete, apiGet, apiPost, apiPut } from './client'

describe('apiGet', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('givenSuccessfulResponse_whenApiGetResolves_thenReturnsParsedJsonBody', async () => {
    const payload = [{ id: 'local-redis' }]
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        json: () => Promise.resolve(payload),
      }),
    )

    const result = await apiGet<typeof payload>('/instances')

    expect(result).toEqual(payload)
    expect(fetch).toHaveBeenCalledWith('/api/instances', { signal: undefined })
  })

  it('givenAbortSignal_whenApiGetCalled_thenForwardsSignalToFetch', async () => {
    const payload = [{ id: 'local-redis' }]
    const controller = new AbortController()
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        json: () => Promise.resolve(payload),
      }),
    )

    await apiGet<typeof payload>('/instances', { signal: controller.signal })

    expect(fetch).toHaveBeenCalledWith('/api/instances', { signal: controller.signal })
  })

  it('givenFailedResponse_whenApiGetRejects_thenThrowsApiErrorWithStatusAndParsedBody', async () => {
    const errorBody = { message: 'Redis cluster down' }
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: false,
        status: 503,
        text: () => Promise.resolve(JSON.stringify(errorBody)),
      }),
    )

    await expect(apiGet('/instances')).rejects.toThrow('Redis cluster down')
    await expect(apiGet('/instances')).rejects.toMatchObject({ status: 503, body: errorBody })
  })

  it('givenFailedResponseWithNonJsonBody_whenApiGetRejects_thenKeepsRawTextAsBody', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: false,
        status: 502,
        text: () => Promise.resolve('<html>Bad Gateway</html>'),
      }),
    )

    await expect(apiGet('/instances')).rejects.toThrow('Request to /instances failed')
    await expect(apiGet('/instances')).rejects.toMatchObject({ status: 502, body: '<html>Bad Gateway</html>' })
  })

  it('givenFailedResponseWithUnreadableBody_whenApiGetRejects_thenFallsBackToDefaultMessage', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: false,
        status: 500,
        text: () => Promise.reject(new Error('Cannot read stream')),
      }),
    )

    await expect(apiGet('/instances')).rejects.toThrow('Request to /instances failed')
    await expect(apiGet('/instances')).rejects.toMatchObject({ status: 500, body: undefined })
  })
})

describe('apiPost', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('givenSuccessfulResponse_whenApiPostResolves_thenReturnsParsedJsonBody', async () => {
    const payload = { success: true, latencyMs: 2, version: '7.2.4', mode: 'STANDALONE', databases: 16 }
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        json: () => Promise.resolve(payload),
      }),
    )

    const result = await apiPost<typeof payload>('/instances/local-redis/test')

    expect(result).toEqual(payload)
    expect(fetch).toHaveBeenCalledWith('/api/instances/local-redis/test', {
      method: 'POST',
      signal: undefined,
    })
  })

  it('givenFailedResponse_whenApiPostRejects_thenThrowsApiErrorWithStatusAndParsedBody', async () => {
    const errorBody = { error: 'CONNECTION_FAILED', message: 'Cannot connect to Redis' }
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: false,
        status: 503,
        text: () => Promise.resolve(JSON.stringify(errorBody)),
      }),
    )

    await expect(apiPost('/instances/local-redis/test')).rejects.toThrow('Cannot connect to Redis')
    await expect(apiPost('/instances/local-redis/test')).rejects.toMatchObject({
      status: 503,
      body: errorBody,
    })
  })

  it('givenJsonBody_whenApiPostAndApiPutCalled_thenSerializesBodyAndSetsContentType', async () => {
    const payload = { key: 'session:1', value: 'ok' }
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        json: () => Promise.resolve(payload),
      }),
    )

    const postResult = await apiPost('/instances/local-redis/databases/0/keys', { body: payload })
    const putResult = await apiPut('/instances/local-redis/databases/0/key?name=session%3A1', {
      body: { value: 'updated' },
    })

    expect(postResult).toEqual(payload)
    expect(putResult).toEqual(payload)
    expect(fetch).toHaveBeenCalledWith('/api/instances/local-redis/databases/0/keys', {
      method: 'POST',
      signal: undefined,
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    })
    expect(fetch).toHaveBeenCalledWith(
      '/api/instances/local-redis/databases/0/key?name=session%3A1',
      {
        method: 'PUT',
        signal: undefined,
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ value: 'updated' }),
      },
    )
  })

  it('givenFailedResponse_whenApiPutAndApiDeleteCalled_thenThrowsApiError', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: false,
        status: 403,
        text: () => Promise.resolve(JSON.stringify({ message: 'Read-only instance' })),
      }),
    )

    await expect(apiPut('/key', { body: { value: 'a' } })).rejects.toThrow('Read-only instance')
    await expect(apiDelete('/key')).rejects.toThrow('Read-only instance')
  })

  it('givenSuccessful204Response_whenApiDeleteCalled_thenResolvesVoid', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        status: 204,
      }),
    )

    await expect(apiDelete('/instances/local-redis/databases/0/key?name=k1')).resolves.toBeUndefined()
  })
})
