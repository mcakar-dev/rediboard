import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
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
    render(<Header />)

    expect(screen.getByRole('heading', { name: 'RediBoard' })).toBeInTheDocument()
  })

  it('givenHeader_whenRendered_thenStacksAboveMobileSidebarOverlayWithOpaqueBackground', () => {
    render(<Header />)

    const header = screen.getByRole('heading', { name: 'RediBoard' }).closest('header')
    expect(header).toHaveClass('relative', 'z-50', 'bg-white', 'dark:bg-neutral-900')
  })

  it('givenLightTheme_whenRendered_thenShowsMoonIconToSwitchToDark', () => {
    render(<Header />)

    expect(screen.getByRole('button', { name: 'Toggle theme' })).toHaveTextContent('🌙')
  })

  it('givenDarkTheme_whenRendered_thenShowsSunIconToSwitchToLight', () => {
    useUiStore.setState({ theme: 'dark' })

    render(<Header />)

    expect(screen.getByRole('button', { name: 'Toggle theme' })).toHaveTextContent('☀️')
  })

  it('givenThemeToggleButton_whenClicked_thenTogglesStoreTheme', async () => {
    const user = userEvent.setup()
    render(<Header />)

    await user.click(screen.getByRole('button', { name: 'Toggle theme' }))

    expect(useUiStore.getState().theme).toBe('dark')
  })

  it('givenSidebarIsClosed_whenRendered_thenToggleButtonReflectsCollapsedState', () => {
    render(<Header />)

    const toggle = screen.getByRole('button', { name: 'Toggle sidebar' })
    expect(toggle).toHaveAttribute('aria-expanded', 'false')
    expect(toggle).toHaveAttribute('aria-controls', 'main-sidebar')
  })

  it('givenSidebarIsOpen_whenRendered_thenToggleButtonReflectsExpandedState', () => {
    useUiStore.setState({ sidebarOpen: true })

    render(<Header />)

    expect(screen.getByRole('button', { name: 'Toggle sidebar' })).toHaveAttribute('aria-expanded', 'true')
  })

  it('givenSidebarToggleButton_whenClicked_thenTogglesSidebarState', async () => {
    const user = userEvent.setup()
    render(<Header />)

    await user.click(screen.getByRole('button', { name: 'Toggle sidebar' }))

    expect(useUiStore.getState().sidebarOpen).toBe(true)
  })

  it('givenConfiguredInstances_whenRendered_thenAutoSelectsFirstInstanceAndAllowsSwitchingInstance', async () => {
    const user = userEvent.setup()
    render(<Header />)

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

    render(<Header />)

    const instanceSelect = screen.getByRole('combobox', { name: 'Active instance' })
    const dbSelect = screen.getByRole('combobox', { name: 'Active database' })
    expect(instanceSelect).toBeDisabled()
    expect(dbSelect).toBeDisabled()
    expect(screen.getByRole('option', { name: 'No instances' })).toBeInTheDocument()
  })

  it('givenDatabaseSelect_whenChanged_thenUpdatesActiveDatabaseInStoreAcrossDb0To15', async () => {
    const user = userEvent.setup()
    render(<Header />)

    const dbSelect = screen.getByRole('combobox', { name: 'Active database' })
    expect(dbSelect).toHaveValue('0')
    expect(screen.getByRole('option', { name: 'DB 0' })).toBeInTheDocument()
    expect(screen.getByRole('option', { name: 'DB 15' })).toBeInTheDocument()

    await user.selectOptions(dbSelect, '9')

    expect(useInstanceStore.getState().activeDatabase).toBe(9)
    expect(dbSelect).toHaveValue('9')
  })
})
