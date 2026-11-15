import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import * as configApi from '@/api/config'
import { useSystemConfig } from './useSystemConfig'

function createWrapper() {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
      },
    },
  })

  return function Wrapper({ children }: { children: ReactNode }) {
    return <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  }
}

describe('useSystemConfig', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('givenConfigEndpoint_whenHookRendered_thenFetchesSystemConfig', async () => {
    const fetchSpy = vi.spyOn(configApi, 'fetchSystemConfig').mockResolvedValue({ cliEnabled: true })

    const { result } = renderHook(() => useSystemConfig(), {
      wrapper: createWrapper(),
    })

    await waitFor(() => expect(result.current.isSuccess).toBe(true))
    expect(result.current.data).toEqual({ cliEnabled: true })
    expect(fetchSpy).toHaveBeenCalledTimes(1)
  })
})
