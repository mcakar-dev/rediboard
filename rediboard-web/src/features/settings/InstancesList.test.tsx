import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { testInstanceConnection } from '@/api/instances'
import type { InstanceSummary } from '@/api/types'
import { useInstances } from '@/hooks/useInstances'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { InstancesList } from './InstancesList'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

vi.mock('@/hooks/useSystemConfig', () => ({
  useSystemConfig: vi.fn(),
}))

vi.mock('@/api/instances', () => ({
  testInstanceConnection: vi.fn(),
}))

const TWO_INSTANCES: InstanceSummary[] = [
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
    id: 'read-only-redis',
    name: 'Read-Only Redis',
    host: 'replica.local',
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

function renderList(initialPath = '/instances') {
  return render(
    <MemoryRouter initialEntries={[initialPath]}>
      <InstancesList />
      <LocationDisplay />
    </MemoryRouter>,
  )
}

describe('InstancesList', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 1 })
    vi.mocked(useSystemConfig).mockReturnValue({
      data: { cliEnabled: true, version: '0.2.0' },
      isError: false,
    } as unknown as ReturnType<typeof useSystemConfig>)
  })

  it('givenInstancesLoading_whenRendered_thenShowsLoadingMessage', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    renderList()

    expect(screen.getByText('Loading instances…')).toBeInTheDocument()
  })

  it('givenInstancesRequestFailed_whenRendered_thenShowsInlineErrorWithoutDuplicateToast', () => {
    const refetch = vi.fn()
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: true,
      refetch,
    } as unknown as ReturnType<typeof useInstances>)

    renderList()

    expect(screen.getByRole('alert')).toHaveTextContent('Failed to load instances.')
    expect(useUiStore.getState().toasts).toHaveLength(0)
  })

  it('givenErrorState_whenRetryClicked_thenCallsRefetch', async () => {
    const user = userEvent.setup()
    const refetch = vi.fn()
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: true,
      refetch,
    } as unknown as ReturnType<typeof useInstances>)

    renderList()
    await user.click(screen.getByRole('button', { name: 'Retry' }))

    expect(refetch).toHaveBeenCalled()
  })

  it('givenInstancesLoaded_whenRendered_thenHighlightsActiveInstanceAndShowsQuickActions', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: TWO_INSTANCES,
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    renderList()

    expect(screen.getByRole('heading', { name: 'Instances' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Name' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Host' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Port' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Mode' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Read-Only' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Status' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Actions' })).toBeInTheDocument()

    expect(screen.getByText('Active')).toBeInTheDocument()
    expect(screen.getByText('Local Redis').closest('tr')).toHaveClass('bg-red-50/50')
    expect(screen.getByText('Read-Only Redis').closest('tr')).not.toHaveClass('bg-red-50/50')
    expect(screen.getByRole('button', { name: 'Browse keys for Local Redis' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Open dashboard for Local Redis' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Open CLI for Local Redis' })).toBeInTheDocument()
    expect(
      screen.getByRole('button', { name: 'Test connection for Local Redis' }),
    ).toBeInTheDocument()
  })

  it('givenQuickActions_whenClicked_thenSelectsInstanceAndNavigatesToTargetView', async () => {
    const user = userEvent.setup()
    vi.mocked(useInstances).mockReturnValue({
      data: TWO_INSTANCES,
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    renderList()

    await user.click(screen.getByRole('button', { name: 'Browse keys for Read-Only Redis' }))
    expect(useInstanceStore.getState().activeInstanceId).toBe('read-only-redis')
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/read-only-redis/databases/1/keys',
    )

    await user.click(screen.getByRole('button', { name: 'Open dashboard for Local Redis' }))
    expect(useInstanceStore.getState().activeInstanceId).toBe('local-redis')
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/local-redis/dashboard',
    )

    await user.click(screen.getByRole('button', { name: 'Open CLI for Read-Only Redis' }))
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/read-only-redis/databases/1/cli',
    )

    await user.click(screen.getByRole('button', { name: 'Local Redis' }))
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/local-redis/databases/1/keys',
    )
  })

  it('givenCliDisabled_whenRendered_thenHidesCliQuickActionButton', () => {
    vi.mocked(useSystemConfig).mockReturnValue({
      data: { cliEnabled: false, version: '0.2.0' },
      isError: false,
    } as unknown as ReturnType<typeof useSystemConfig>)
    vi.mocked(useInstances).mockReturnValue({
      data: [TWO_INSTANCES[0]],
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    renderList()

    expect(
      screen.queryByRole('button', { name: 'Open CLI for Local Redis' }),
    ).not.toBeInTheDocument()
  })

  it('givenSystemConfigUndefined_whenRendered_thenShowsCliQuickActionButtonByDefault', () => {
    vi.mocked(useSystemConfig).mockReturnValue({
      data: undefined,
      isError: false,
    } as unknown as ReturnType<typeof useSystemConfig>)
    vi.mocked(useInstances).mockReturnValue({
      data: [TWO_INSTANCES[0]],
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    renderList()

    expect(screen.getByRole('button', { name: 'Open CLI for Local Redis' })).toBeInTheDocument()
  })

  it('givenLoadedInstances_whenRefreshAllSucceeds_thenTriggersRefetchAndAddsSuccessToast', async () => {
    const user = userEvent.setup()
    const refetch = vi.fn().mockResolvedValue({ isError: false })
    vi.mocked(useInstances).mockReturnValue({
      data: [TWO_INSTANCES[0]],
      isLoading: false,
      isError: false,
      refetch,
    } as unknown as ReturnType<typeof useInstances>)

    renderList()
    await user.click(screen.getByRole('button', { name: 'Refresh All' }))

    expect(refetch).toHaveBeenCalled()
    expect(useUiStore.getState().toasts).toHaveLength(1)
    expect(useUiStore.getState().toasts[0].message).toBe('Instance connections refreshed')
    expect(useUiStore.getState().toasts[0].variant).toBe('info')
  })

  it('givenLoadedInstances_whenRefreshAllFails_thenAddsErrorToast', async () => {
    const user = userEvent.setup()
    const refetch = vi.fn().mockResolvedValue({ isError: true })
    vi.mocked(useInstances).mockReturnValue({
      data: [TWO_INSTANCES[0]],
      isLoading: false,
      isError: false,
      refetch,
    } as unknown as ReturnType<typeof useInstances>)

    renderList()
    await user.click(screen.getByRole('button', { name: 'Refresh All' }))

    expect(refetch).toHaveBeenCalled()
    expect(useUiStore.getState().toasts).toHaveLength(1)
    expect(useUiStore.getState().toasts[0].message).toBe('Failed to refresh instance connections')
    expect(useUiStore.getState().toasts[0].variant).toBe('error')
  })

  it('givenLoadedInstance_whenTestConnectionSucceeds_thenShowsLatencyInlineAndToast', async () => {
    const user = userEvent.setup()
    vi.mocked(useInstances).mockReturnValue({
      data: [TWO_INSTANCES[0]],
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)
    vi.mocked(testInstanceConnection).mockResolvedValue({
      success: true,
      latencyMs: 2,
      version: '7.2.4',
      mode: 'STANDALONE',
      databases: 16,
    })

    renderList()
    await user.click(screen.getByRole('button', { name: 'Test connection for Local Redis' }))

    expect(testInstanceConnection).toHaveBeenCalledWith('local-redis')
    expect(screen.getByText('· 2ms')).toBeInTheDocument()
    expect(useUiStore.getState().toasts[0].message).toBe('Connected in 2ms — Redis 7.2.4')
    expect(useUiStore.getState().toasts[0].variant).toBe('success')
  })

  it('givenLoadedInstance_whenTestConnectionRejectsWithError_thenAddsErrorToastWithErrorMessage', async () => {
    const user = userEvent.setup()
    vi.mocked(useInstances).mockReturnValue({
      data: [{ ...TWO_INSTANCES[0], status: 'DISCONNECTED' }],
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)
    vi.mocked(testInstanceConnection).mockRejectedValue(
      new Error('Cannot connect to Redis instance'),
    )

    renderList()
    await user.click(screen.getByRole('button', { name: 'Test connection for Local Redis' }))

    expect(useUiStore.getState().toasts[0].message).toBe('Cannot connect to Redis instance')
    expect(useUiStore.getState().toasts[0].variant).toBe('error')
  })

  it('givenLoadedInstance_whenTestConnectionRejectsWithNonErrorValue_thenAddsFallbackErrorToast', async () => {
    const user = userEvent.setup()
    vi.mocked(useInstances).mockReturnValue({
      data: [{ ...TWO_INSTANCES[0], status: 'DISCONNECTED' }],
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)
    vi.mocked(testInstanceConnection).mockRejectedValue('unexpected failure')

    renderList()
    await user.click(screen.getByRole('button', { name: 'Test connection for Local Redis' }))

    expect(useUiStore.getState().toasts[0].message).toBe('Connection test failed')
    expect(useUiStore.getState().toasts[0].variant).toBe('error')
  })

  it('givenTestConnectionInFlight_whenClickedRepeatedly_thenDisablesButtonUntilResolved', async () => {
    const user = userEvent.setup()
    let resolveProbe!: (value: Awaited<ReturnType<typeof testInstanceConnection>>) => void
    vi.mocked(testInstanceConnection).mockClear()
    vi.mocked(testInstanceConnection).mockReturnValue(
      new Promise((resolve) => {
        resolveProbe = resolve
      }),
    )
    vi.mocked(useInstances).mockReturnValue({
      data: [TWO_INSTANCES[0]],
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    renderList()
    const button = screen.getByRole('button', { name: 'Test connection for Local Redis' })

    await user.click(button)
    expect(button).toBeDisabled()
    expect(button).toHaveTextContent('Testing…')

    await user.click(button)
    expect(testInstanceConnection).toHaveBeenCalledTimes(1)

    await act(async () => {
      resolveProbe({
        success: true,
        latencyMs: 4,
        version: '7.2.4',
        mode: 'STANDALONE',
        databases: 16,
      })
    })

    expect(button).not.toBeDisabled()
    expect(button).toHaveTextContent('Test Connection')
  })

  it('givenNoInstancesConfigured_whenRendered_thenShowsEmptyStateMessage', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: [] as InstanceSummary[],
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    renderList()

    expect(screen.getByText('No instances configured.')).toBeInTheDocument()
  })

  it('givenUndefinedInstancesData_whenRendered_thenShowsEmptyStateMessage', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    renderList()

    expect(screen.getByText('No instances configured.')).toBeInTheDocument()
  })
})
