import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { describe, expect, it, vi } from 'vitest'
import { fetchInstances } from '@/api/instances'
import { useInstances } from './useInstances'

vi.mock('@/api/instances', () => ({
  fetchInstances: vi.fn(),
}))

function createWrapper() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  })
  return function Wrapper({ children }: { children: ReactNode }) {
    return <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  }
}

describe('useInstances', () => {
  it('givenInstancesFetchedSuccessfully_whenHookSettles_thenExposesData', async () => {
    const instances = [
      {
        id: 'local-redis',
        name: 'Local Redis',
        host: 'localhost',
        port: 6379,
        status: 'CONNECTED' as const,
        mode: 'STANDALONE' as const,
        readOnly: false,
      },
    ]
    vi.mocked(fetchInstances).mockResolvedValue(instances)

    const { result } = renderHook(() => useInstances(), { wrapper: createWrapper() })

    await waitFor(() => expect(result.current.isSuccess).toBe(true))
    expect(result.current.data).toEqual(instances)
    expect(fetchInstances).toHaveBeenCalledWith(expect.objectContaining({ signal: expect.any(AbortSignal) }))
  })
})
