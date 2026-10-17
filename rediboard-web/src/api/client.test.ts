import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiGet } from './client'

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
