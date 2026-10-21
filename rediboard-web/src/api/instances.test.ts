import { describe, expect, it, vi } from 'vitest'
import { apiGet, apiPost } from './client'
import { fetchInstances, testInstanceConnection } from './instances'

vi.mock('./client', () => ({
  apiGet: vi.fn(),
  apiPost: vi.fn(),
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

describe('testInstanceConnection', () => {
  it('givenInstanceId_whenTestInstanceConnectionCalled_thenDelegatesToApiPostWithEncodedId', async () => {
    const response = {
      success: true,
      latencyMs: 2,
      version: '7.2.4',
      mode: 'STANDALONE' as const,
      databases: 16,
    }
    vi.mocked(apiPost).mockResolvedValue(response)

    const result = await testInstanceConnection('localhost-6379-0')

    expect(apiPost).toHaveBeenCalledWith('/instances/localhost-6379-0/test', undefined)
    expect(result).toEqual(response)
  })
})
