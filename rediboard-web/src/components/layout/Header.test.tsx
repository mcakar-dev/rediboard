import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import { useInstances } from '@/hooks/useInstances'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { Header } from './Header'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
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

function renderWithRouter(initialPath = '/instances') {
  return render(
    <MemoryRouter initialEntries={[initialPath]}>
      <Header />
      <LocationDisplay />
    </MemoryRouter>,
  )
}

describe('Header', () => {
  beforeEach(() => {
    localStorage.clear()
    useUiStore.setState({ theme: 'light', sidebarOpen: false })
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    vi.mocked(useInstances).mockReturnValue({
      data: CONFIGURED_INSTANCES,
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)
  })

  it('givenHeader_whenRendered_thenShowsAppTitle', () => {
    renderWithRouter()

    expect(screen.getByRole('heading', { name: 'RediBoard' })).toBeInTheDocument()
  })

  it('givenHeader_whenRendered_thenStacksAboveMobileSidebarOverlayWithOpaqueBackground', () => {
    renderWithRouter()

    const header = screen.getByRole('heading', { name: 'RediBoard' }).closest('header')
    expect(header).toHaveClass('relative', 'z-50', 'bg-white', 'dark:bg-neutral-900')
  })

  it('givenLightTheme_whenRendered_thenShowsMoonIconToSwitchToDark', () => {
    renderWithRouter()

    expect(screen.getByRole('button', { name: 'Toggle theme' })).toHaveTextContent('🌙')
  })

  it('givenDarkTheme_whenRendered_thenShowsSunIconToSwitchToLight', () => {
    useUiStore.setState({ theme: 'dark' })

    renderWithRouter()

    expect(screen.getByRole('button', { name: 'Toggle theme' })).toHaveTextContent('☀️')
  })

  it('givenThemeToggleButton_whenClicked_thenTogglesStoreTheme', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    await user.click(screen.getByRole('button', { name: 'Toggle theme' }))

    expect(useUiStore.getState().theme).toBe('dark')
  })

  it('givenSidebarIsClosed_whenRendered_thenToggleButtonReflectsCollapsedState', () => {
    renderWithRouter()

    const toggle = screen.getByRole('button', { name: 'Toggle sidebar' })
    expect(toggle).toHaveAttribute('aria-expanded', 'false')
    expect(toggle).toHaveAttribute('aria-controls', 'main-sidebar')
  })

  it('givenSidebarIsOpen_whenRendered_thenToggleButtonReflectsExpandedState', () => {
    useUiStore.setState({ sidebarOpen: true })

    renderWithRouter()

    expect(screen.getByRole('button', { name: 'Toggle sidebar' })).toHaveAttribute('aria-expanded', 'true')
  })

  it('givenSidebarToggleButton_whenClicked_thenTogglesSidebarState', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    await user.click(screen.getByRole('button', { name: 'Toggle sidebar' }))

    expect(useUiStore.getState().sidebarOpen).toBe(true)
  })

  it('givenConfiguredInstances_whenRendered_thenAutoSelectsFirstInstanceAndAllowsSwitchingInstance', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    const instanceSelect = screen.getByRole('combobox', { name: 'Active instance' })
    expect(instanceSelect).toHaveValue('local-redis')
    expect(useInstanceStore.getState().activeInstanceId).toBe('local-redis')

    await user.selectOptions(instanceSelect, 'staging-redis')

    expect(useInstanceStore.getState().activeInstanceId).toBe('staging-redis')
  })

  it('givenNoConfiguredInstances_whenRendered_thenDisablesInstanceAndDatabaseSelectsWithPlaceholderOption', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: [],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    renderWithRouter()

    const instanceSelect = screen.getByRole('combobox', { name: 'Active instance' })
    const dbSelect = screen.getByRole('combobox', { name: 'Active database' })
    expect(instanceSelect).toBeDisabled()
    expect(dbSelect).toBeDisabled()
    expect(screen.getByRole('option', { name: 'No instances' })).toBeInTheDocument()
  })

  it('givenDatabaseSelect_whenChanged_thenUpdatesActiveDatabaseInStoreAcrossDb0To15', async () => {
    const user = userEvent.setup()
    renderWithRouter()

    const dbSelect = screen.getByRole('combobox', { name: 'Active database' })
    expect(dbSelect).toHaveValue('0')
    expect(screen.getByRole('option', { name: 'DB 0' })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: 'DB 15' })).toBeInTheDocument()

    await user.selectOptions(dbSelect, '9')

    expect(useInstanceStore.getState().activeDatabase).toBe(9)
    expect(dbSelect).toHaveValue('9')
  })

  it('givenKeyBrowserRoute_whenDatabaseChanged_thenUpdatesStoreAndNavigatesToNewDatabaseRoute', async () => {
    const user = userEvent.setup()
    renderWithRouter('/instances/local-redis/databases/0/keys')

    const dbSelect = screen.getByRole('combobox', { name: 'Active database' })
    await user.selectOptions(dbSelect, '1')

    expect(useInstanceStore.getState().activeDatabase).toBe(1)
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/local-redis/databases/1/keys',
    )
  })

  it('givenKeyBrowserRoute_whenInstanceChanged_thenUpdatesStoreAndNavigatesToNewInstanceRoute', async () => {
    const user = userEvent.setup()
    renderWithRouter('/instances/local-redis/databases/0/keys')

    const instanceSelect = screen.getByRole('combobox', { name: 'Active instance' })
    await user.selectOptions(instanceSelect, 'staging-redis')

    expect(useInstanceStore.getState().activeInstanceId).toBe('staging-redis')
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/staging-redis/databases/0/keys',
    )
  })

  it('givenInstancesRoute_whenDatabaseChanged_thenUpdatesStoreWithoutNavigatingAway', async () => {
    const user = userEvent.setup()
    renderWithRouter('/instances')

    const dbSelect = screen.getByRole('combobox', { name: 'Active database' })
    await user.selectOptions(dbSelect, '3')

    expect(useInstanceStore.getState().activeDatabase).toBe(3)
    expect(screen.getByTestId('current-location')).toHaveTextContent('/instances')
  })

  it('givenCliRoute_whenInstanceOrDatabaseChanged_thenNavigatesToParameterizedCliRoute', async () => {
    const user = userEvent.setup()
    renderWithRouter('/instances/local-redis/databases/0/cli')

    const instanceSelect = screen.getByRole('combobox', { name: 'Active instance' })
    await user.selectOptions(instanceSelect, 'staging-redis')
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/staging-redis/databases/0/cli',
    )

    const dbSelect = screen.getByRole('combobox', { name: 'Active database' })
    await user.selectOptions(dbSelect, '4')
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/staging-redis/databases/4/cli',
    )
  })

  it('givenDashboardRoute_whenInstanceChanged_thenNavigatesAndDatabaseChangeStaysOnDashboard', async () => {
    const user = userEvent.setup()
    renderWithRouter('/instances/local-redis/dashboard')

    const instanceSelect = screen.getByRole('combobox', { name: 'Active instance' })
    await user.selectOptions(instanceSelect, 'staging-redis')
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/staging-redis/dashboard',
    )

    const dbSelect = screen.getByRole('combobox', { name: 'Active database' })
    await user.selectOptions(dbSelect, '2')
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/staging-redis/dashboard',
    )
  })

  it('givenNoActiveInstance_whenInstanceOrDatabaseSelectFiresChange_thenReturnsEarlyWithoutNavigating', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: [],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)
    renderWithRouter('/keys')

    const instanceSelect = screen.getByRole('combobox', { name: 'Active instance' })
    fireEvent.change(instanceSelect, { target: { value: '' } })
    expect(useInstanceStore.getState().activeInstanceId).toBeNull()

    const dbSelect = screen.getByRole('combobox', { name: 'Active database' })
    fireEvent.change(dbSelect, { target: { value: '5' } })
    expect(useInstanceStore.getState().activeDatabase).toBe(5)
    expect(screen.getByTestId('current-location')).toHaveTextContent('/keys')
  })
})
