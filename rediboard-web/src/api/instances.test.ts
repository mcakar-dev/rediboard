import { describe, expect, it, vi } from 'vitest'
import { apiGet } from './client'
import { fetchInstances } from './instances'

vi.mock('./client', () => ({
  apiGet: vi.fn(),
}))

describe('fetchInstances', () => {
  it('givenInstancesEndpoint_whenFetchInstancesCalled_thenDelegatesToApiGetWithCorrectPath', async () => {
    const instances = [
      {
        id: 'local-redis',
        name: 'Local Redis',
        host: 'localhost',
        port: 6379,
        status: 'CONNECTED',
        mode: 'STANDALONE',
        readOnly: false,
      },
    ]
    vi.mocked(apiGet).mockResolvedValue(instances)

    const result = await fetchInstances()

    expect(apiGet).toHaveBeenCalledWith('/instances', undefined)
    expect(result).toEqual(instances)
  })

  it('givenAbortSignal_whenFetchInstancesCalled_thenForwardsOptionsToApiGet', async () => {
    vi.mocked(apiGet).mockResolvedValue([])
    const options = { signal: new AbortController().signal }

    await fetchInstances(options)

    expect(apiGet).toHaveBeenCalledWith('/instances', options)
  })
})
