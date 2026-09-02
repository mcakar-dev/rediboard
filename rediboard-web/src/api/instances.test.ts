import { describe, expect, it, vi } from 'vitest'
import { apiGet } from './client'
import { fetchInstances } from './instances'

vi.mock('./client', () => ({
  apiGet: vi.fn(),
}))

describe('fetchInstances', () => {
  it('given the instances endpoint, when fetchInstances is called, then it delegates to apiGet with the correct path', async () => {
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

    expect(apiGet).toHaveBeenCalledWith('/instances')
    expect(result).toEqual(instances)
  })
})
