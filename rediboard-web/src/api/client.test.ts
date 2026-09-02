import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, apiGet } from './client'

describe('apiGet', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('given a successful response, when apiGet resolves, then returns the parsed JSON body', async () => {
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
    expect(fetch).toHaveBeenCalledWith('/api/instances')
  })

  it('given a failed response, when apiGet rejects, then throws an ApiError with the status', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: false,
        status: 503,
        json: () => Promise.resolve(undefined),
      }),
    )

    await expect(apiGet('/instances')).rejects.toBeInstanceOf(ApiError)
    await expect(apiGet('/instances')).rejects.toMatchObject({ status: 503 })
  })
})
