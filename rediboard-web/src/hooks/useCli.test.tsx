import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { renderHook } from '@testing-library/react'
import type { ReactNode } from 'react'
import { describe, expect, it, vi } from 'vitest'
import * as cliApi from '@/api/cli'
import { useExecuteCliCommand } from './useCli'

function createWrapper(queryClient: QueryClient) {
  return function Wrapper({ children }: { children: ReactNode }) {
    return <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  }
}

describe('useExecuteCliCommand', () => {
  it('givenWriteAndReadOnlyCommands_whenMutateSucceeds_thenInvalidatesKeyQueriesOnlyOnMutatingCommands', async () => {
    const queryClient = new QueryClient({ defaultOptions: { mutations: { retry: false } } })
    const invalidateSpy = vi.spyOn(queryClient, 'invalidateQueries')
    vi.spyOn(cliApi, 'executeCliCommand')
      .mockResolvedValueOnce({
        command: 'PING',
        executionTimeMs: 1,
        result: { type: 'status', value: 'PONG' },
      })
      .mockResolvedValueOnce({
        command: 'SET k v',
        executionTimeMs: 2,
        result: { type: 'status', value: 'OK' },
      })

    const { result } = renderHook(() => useExecuteCliCommand('local-redis', 1), {
      wrapper: createWrapper(queryClient),
    })

    const pingResponse = await result.current.mutateAsync({ command: 'PING' })
    expect(pingResponse.result.value).toBe('PONG')
    expect(invalidateSpy).not.toHaveBeenCalled()

    const setResponse = await result.current.mutateAsync({ command: 'SET k v' })
    expect(setResponse.result.value).toBe('OK')
    expect(invalidateSpy).toHaveBeenCalledWith({ queryKey: ['keys', 'local-redis', 1] })
    expect(invalidateSpy).toHaveBeenCalledWith({ queryKey: ['key-detail', 'local-redis', 1] })
  })
})
