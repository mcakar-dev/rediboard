import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useInstances } from './hooks/useInstances'
import { useKeyScan } from './hooks/useKeyScan'
import { useInstanceInfo, useInstanceMetricsStream } from './hooks/useMonitoring'
import { useSavedViews } from './hooks/useSavedViews'
import { useSystemConfig } from './hooks/useSystemConfig'
import { useInstanceStore } from './stores/instanceStore'
import App, { AppRoutes } from './App'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

vi.mock('@/hooks/useSystemConfig', () => ({
  useSystemConfig: vi.fn(),
}))

vi.mock('@/hooks/useKeyScan', () => ({
  useKeyScan: vi.fn(),
}))

vi.mock('@/hooks/useMonitoring', () => ({
  DEFAULT_INFO_SECTION: 'all',
  useInstanceInfo: vi.fn(),
  useInstanceMetricsStream: vi.fn(),
}))

vi.mock('@/hooks/useSavedViews', () => ({
  useSavedViews: vi.fn(),
  useSavedViewMutations: vi.fn(() => ({
    createView: { mutateAsync: vi.fn(), isPending: false },
    deleteView: { mutateAsync: vi.fn(), isPending: false },
  })),
}))

describe('App', () => {
  beforeEach(() => {
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
    } as ReturnType<typeof useInstances>)
    vi.mocked(useSystemConfig).mockReturnValue({
      data: { cliEnabled: true, version: '0.1.1' },
      isPending: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useSystemConfig>)
    vi.mocked(useKeyScan).mockReturnValue({
      keys: [],
      totalEstimate: 0,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: false,
      loadMore: vi.fn(),
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useKeyScan>)
    vi.mocked(useInstanceInfo).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstanceInfo>)
    vi.mocked(useInstanceMetricsStream).mockReturnValue({
      status: 'IDLE',
      history: [],
      latestSnapshot: null,
    })
    vi.mocked(useSavedViews).mockReturnValue({
      data: [],
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useSavedViews>)
  })

  afterEach(() => {
    window.history.replaceState({}, '', '/')
  })

  it('givenAppRenders_whenInstancesAreLoading_thenShowsRediBoardHeadingAndLazyRoute', async () => {
    render(<App />)

    expect(screen.getByRole('heading', { name: 'RediBoard' })).toBeInTheDocument()
    await waitFor(() => {
      expect(screen.getAllByText('Loading instances…')).toHaveLength(2)
    })
  })

  it('givenLazyRoutesAndUnknownPath_whenRendered_thenLoadsEachViewAndRedirectsUnknownToInstances', async () => {
    const queryClient = new QueryClient({
      defaultOptions: { queries: { retry: false } },
    })

    const { unmount: unmountKeys } = render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={['/keys']}>
          <AppRoutes />
        </MemoryRouter>
      </QueryClientProvider>,
    )
    expect(await screen.findByText('Select an instance to browse keys.')).toBeInTheDocument()
    unmountKeys()

    const { unmount: unmountCli } = render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={['/cli']}>
          <AppRoutes />
        </MemoryRouter>
      </QueryClientProvider>,
    )
    expect(await screen.findByText('No Redis Instance Selected')).toBeInTheDocument()
    unmountCli()

    const { unmount: unmountDashboard } = render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={['/dashboard']}>
          <AppRoutes />
        </MemoryRouter>
      </QueryClientProvider>,
    )
    expect(await screen.findByText('No Redis Instance Selected')).toBeInTheDocument()
    unmountDashboard()

    const { unmount: unmountViews } = render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={['/views']}>
          <AppRoutes />
        </MemoryRouter>
      </QueryClientProvider>,
    )
    expect(await screen.findByText('No saved views yet')).toBeInTheDocument()
    unmountViews()

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={['/non-existent-route']}>
          <AppRoutes />
        </MemoryRouter>
      </QueryClientProvider>,
    )
    await waitFor(() => {
      expect(screen.getAllByText('Loading instances…')).toHaveLength(2)
    })
  })
})
