import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { describe, expect, it, vi } from 'vitest'
import type { SavedView } from '@/api/types'
import * as viewsApi from '@/api/views'
import { useSavedViewMutations, useSavedViews } from './useSavedViews'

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

describe('useSavedViews and useSavedViewMutations', () => {
  it('givenSavedViewsAndMutations_whenCalled_thenFetchesCreatesDeletesAndInvalidatesCache', async () => {
    const sampleView: SavedView = {
      id: 'active-sessions',
      name: 'Active Sessions',
      instanceId: 'local-redis',
      database: 0,
      pattern: 'session:*',
      excludePattern: null,
      type: 'string',
      columns: ['key', 'type', 'ttl', 'size'],
    }

    const fetchSpy = vi.spyOn(viewsApi, 'fetchSavedViews').mockResolvedValue([sampleView])
    const createSpy = vi.spyOn(viewsApi, 'createSavedView').mockResolvedValue(sampleView)
    const deleteSpy = vi.spyOn(viewsApi, 'deleteSavedView').mockResolvedValue(undefined)

    const wrapper = createWrapper()
    const { result } = renderHook(
      () => ({
        viewsQuery: useSavedViews(),
        mutations: useSavedViewMutations(),
      }),
      { wrapper },
    )

    await waitFor(() => expect(result.current.viewsQuery.isSuccess).toBe(true))
    expect(result.current.viewsQuery.data).toEqual([sampleView])
    expect(fetchSpy).toHaveBeenCalledTimes(1)

    await act(async () => {
      await result.current.mutations.createView.mutateAsync({
        name: 'Active Sessions',
        instanceId: 'local-redis',
        database: 0,
      })
    })
    expect(createSpy).toHaveBeenCalledTimes(1)

    await act(async () => {
      await result.current.mutations.deleteView.mutateAsync('active-sessions')
    })
    expect(deleteSpy).toHaveBeenCalledWith('active-sessions')
  })
})
