import { afterEach, describe, expect, it, vi } from 'vitest'
import { fetchSystemConfig } from './config'

describe('config API', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('givenConfigEndpoint_whenFetchSystemConfigCalled_thenReturnsParsedConfig', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(JSON.stringify({ cliEnabled: false, version: '0.1.1' }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    )
    const controller = new AbortController()

    const result = await fetchSystemConfig({ signal: controller.signal })

    expect(result).toEqual({ cliEnabled: false, version: '0.1.1' })
    expect(fetchSpy).toHaveBeenCalledWith(
      '/api/config',
      expect.objectContaining({
        method: 'GET',
        headers: { Accept: 'application/json' },
        signal: expect.any(AbortSignal),
      }),
    )
  })
})
