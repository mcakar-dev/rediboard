import { afterEach, describe, expect, it, vi } from 'vitest'
import { DEFAULT_REQUEST_TIMEOUT_MS, apiDelete, apiGet, apiPost, apiPut } from './client'

describe('apiGet', () => {
  afterEach(() => {
    vi.useRealTimers()
    vi.unstubAllGlobals()
  })

  it('givenSuccessfulResponse_whenApiGetResolves_thenReturnsParsedJsonBody', async () => {
    const payload = [{ id: 'local-redis' }]
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        status: 200,
        json: () => Promise.resolve(payload),
      }),
    )

    const result = await apiGet<typeof payload>('/instances')

    expect(result).toEqual(payload)
    expect(fetch).toHaveBeenCalledWith('/api/instances', {
      method: 'GET',
      signal: expect.any(AbortSignal),
      headers: { Accept: 'application/json' },
    })
  })

  it('givenAbortSignal_whenApiGetCalled_thenBridgesCallerAbortAndHandlesPreAbortedSignal', async () => {
    const payload = [{ id: 'local-redis' }]
    const controller = new AbortController()
    const capturedSignals: AbortSignal[] = []
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((_url: string, init: RequestInit) => {
        if (init.signal) {
          capturedSignals.push(init.signal)
        }
        return Promise.resolve({
          ok: true,
          status: 200,
          json: () => Promise.resolve(payload),
        })
      }),
    )

    await apiGet<typeof payload>('/instances', { signal: controller.signal })
    expect(capturedSignals[0]?.aborted).toBe(false)

    controller.abort()
    await apiGet<typeof payload>('/instances', { signal: controller.signal })
    expect(capturedSignals[1]?.aborted).toBe(true)

    const liveController = new AbortController()
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((_url: string, init: RequestInit) => {
        liveController.abort()
        return Promise.resolve({
          ok: true,
          status: 200,
          json: () => Promise.resolve(init.signal?.aborted),
        })
      }),
    )
    const abortedDuringFetch = await apiGet<boolean>('/instances', {
      signal: liveController.signal,
    })
    expect(abortedDuringFetch).toBe(true)
  })

  it('givenSlowRequest_whenTimeoutElapses_thenAbortsRequestSignal', async () => {
    vi.useFakeTimers()
    let capturedSignal: AbortSignal | null | undefined
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((_url: string, init: RequestInit) => {
        capturedSignal = init.signal
        return new Promise(() => {})
      }),
    )

    void apiGet('/instances', { timeoutMs: 500 })
    expect(capturedSignal?.aborted).toBe(false)
    await vi.advanceTimersByTimeAsync(500)
    expect(capturedSignal?.aborted).toBe(true)
    expect(DEFAULT_REQUEST_TIMEOUT_MS).toBe(30_000)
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

  it('givenFailedResponseWithNonJsonBody_whenApiGetRejects_thenStripsQueryFromFallbackMessage', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: false,
        status: 502,
        text: () => Promise.resolve('<html>Bad Gateway</html>'),
      }),
    )

    await expect(apiGet('/instances?secret=token')).rejects.toThrow('Request to /instances failed')
    await expect(apiGet('/instances?secret=token')).rejects.toMatchObject({
      status: 502,
      body: '<html>Bad Gateway</html>',
    })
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
        status: 200,
        json: () => Promise.resolve(payload),
      }),
    )

    const result = await apiPost<typeof payload>('/instances/local-redis/test')

    expect(result).toEqual(payload)
    expect(fetch).toHaveBeenCalledWith('/api/instances/local-redis/test', {
      method: 'POST',
      signal: expect.any(AbortSignal),
      headers: { Accept: 'application/json' },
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
        status: 200,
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
      signal: expect.any(AbortSignal),
      headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    })
    expect(fetch).toHaveBeenCalledWith(
      '/api/instances/local-redis/databases/0/key?name=session%3A1',
      {
        method: 'PUT',
        signal: expect.any(AbortSignal),
        headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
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

  it('given204ResponseOnExpectBodyRequest_whenApiPostCalled_thenResolvesUndefinedWithoutParsingJson', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        status: 204,
      }),
    )

    await expect(apiPost('/instances/local-redis/noop')).resolves.toBeUndefined()
  })

  it('givenOkResponseWithMalformedJson_whenApiPostCalled_thenThrowsApiError', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        status: 200,
        json: () => Promise.reject(new SyntaxError('Unexpected token <')),
      }),
    )

    await expect(apiPost('/instances/local-redis/test')).rejects.toMatchObject({
      name: 'ApiError',
      status: 200,
      message: 'Invalid JSON response from server',
    })
  })
})
