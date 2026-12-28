import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import { useInstances } from '@/hooks/useInstances'
import { useInstanceInfo } from '@/hooks/useMonitoring'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { Header } from './Header'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

vi.mock('@/hooks/useMonitoring', () => ({
  DEFAULT_INFO_SECTION: 'all',
  useInstanceInfo: vi.fn(),
}))

const CONFIGURED_INSTANCES: InstanceSummary[] = [
  {
    id: 'local-redis',
    name: 'Local Redis',
    host: 'localhost',
    port: 6379,
    status: 'CONNECTED',
    mode: 'STANDALONE',
    readOnly: false,
  },
  {
    id: 'staging-redis',
    name: 'Staging Redis',
    host: 'staging.local',
    port: 6380,
    status: 'CONNECTED',
    mode: 'STANDALONE',
    readOnly: true,
  },
]

function LocationDisplay() {
  const location = useLocation()
  return <div data-testid="current-location">{location.pathname}</div>
}

function renderWithProviders(initialPath = '/instances') {
  const queryClient = new QueryClient()
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Header />
        <LocationDisplay />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('Header', () => {
  beforeEach(() => {
    localStorage.clear()
    useUiStore.setState({ theme: 'light', sidebarOpen: false, commandPaletteOpen: false, toasts: [] })
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    vi.mocked(useInstances).mockReturnValue({
      data: CONFIGURED_INSTANCES,
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)
    vi.mocked(useInstanceInfo).mockReturnValue({
      data: undefined,
      isFetching: false,
    } as unknown as ReturnType<typeof useInstanceInfo>)
  })

  it('givenHeader_whenRendered_thenShowsAppTitleAndStacksAboveMobileOverlay', () => {
    renderWithProviders()

    const heading = screen.getByRole('heading', { name: 'RediBoard' })
    expect(heading).toBeInTheDocument()
    const header = heading.closest('header')
    expect(header).toHaveClass('relative', 'z-50', 'bg-white', 'dark:bg-neutral-900')
  })

  it('givenThemeToggle_whenClicked_thenSwitchesThemeAndUpdatesIcon', async () => {
    const user = userEvent.setup()
    const { rerender } = renderWithProviders()

    const themeButton = screen.getByRole('button', { name: 'Toggle theme' })
    expect(themeButton.querySelector('svg')).toBeInTheDocument()
    await user.click(themeButton)
    expect(useUiStore.getState().theme).toBe('dark')

    rerender(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
          <Header />
          <LocationDisplay />
        </MemoryRouter>
      </QueryClientProvider>,
    )
    expect(screen.getByRole('button', { name: 'Toggle theme' }).querySelector('svg')).toBeInTheDocument()
  })

  it('givenCommandPaletteButton_whenClicked_thenOpensCommandPaletteInStore', async () => {
    const user = userEvent.setup()
    renderWithProviders()

    await user.click(screen.getByRole('button', { name: 'Open command palette' }))

    expect(useUiStore.getState().commandPaletteOpen).toBe(true)
  })

  it('givenSidebarToggle_whenClicked_thenReflectsAndTogglesSidebarState', async () => {
    const user = userEvent.setup()
    renderWithProviders()

    const toggle = screen.getByRole('button', { name: 'Toggle sidebar' })
    expect(toggle).toHaveAttribute('aria-expanded', 'false')
    expect(toggle).toHaveAttribute('aria-controls', 'main-sidebar')

    await user.click(toggle)
    expect(useUiStore.getState().sidebarOpen).toBe(true)
    expect(screen.getByRole('button', { name: 'Toggle sidebar' })).toHaveAttribute(
      'aria-expanded',
      'true',
    )
  })

  it('givenConfiguredInstances_whenRendered_thenAutoSelectsFirstInstanceAndAllowsSwitching', async () => {
    const user = userEvent.setup()
    renderWithProviders()

    const instanceTrigger = screen.getByRole('button', { name: 'Active instance' })
    expect(instanceTrigger).toHaveTextContent('Local Redis')
    expect(useInstanceStore.getState().activeInstanceId).toBe('local-redis')
    expect(screen.queryByTestId('header-readonly-badge')).not.toBeInTheDocument()

    await user.click(instanceTrigger)
    await user.click(screen.getByRole('button', { name: /Staging Redis/i }))

    expect(useInstanceStore.getState().activeInstanceId).toBe('staging-redis')
    expect(screen.getByTestId('header-readonly-badge')).toHaveTextContent('Read-Only')
  })

  it('givenNoConfiguredInstances_whenRendered_thenDisablesInstanceAndDatabaseTriggers', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    renderWithProviders()

    const instanceTrigger = screen.getByRole('button', { name: 'Active instance' })
    const dbTrigger = screen.getByRole('button', { name: 'Active database' })
    expect(instanceTrigger).toBeDisabled()
    expect(instanceTrigger).toHaveTextContent('No instances')
    expect(dbTrigger).toBeDisabled()
  })

  it('givenKeyBrowserRoute_whenSwitchingDatabaseAndInstance_thenUpdatesStoreAndUrl', async () => {
    const user = userEvent.setup()
    renderWithProviders('/instances/local-redis/databases/0/keys')

    await user.click(screen.getByRole('button', { name: 'Active database' }))
    await user.click(screen.getByRole('button', { name: 'DB 1' }))
    expect(useInstanceStore.getState().activeDatabase).toBe(1)
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/local-redis/databases/1/keys',
    )

    await user.click(screen.getByRole('button', { name: 'Active instance' }))
    await user.click(screen.getByRole('button', { name: /Staging Redis/i }))
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/staging-redis/databases/1/keys',
    )
  })
})
