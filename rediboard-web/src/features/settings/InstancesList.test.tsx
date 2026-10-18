import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import { useInstances } from '@/hooks/useInstances'
import { useUiStore } from '@/stores/uiStore'
import { InstancesList } from './InstancesList'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

describe('InstancesList', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
  })

  it('givenInstancesLoading_whenRendered_thenShowsLoadingMessage', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    render(<InstancesList />)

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

    render(<InstancesList />)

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

    render(<InstancesList />)
    await user.click(screen.getByRole('button', { name: 'Retry' }))

    expect(refetch).toHaveBeenCalled()
  })

  it('givenInstancesLoaded_whenRendered_thenListsEveryColumnValueAndRefreshButton', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: [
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
      ],
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    render(<InstancesList />)

    expect(screen.getByRole('columnheader', { name: 'Name' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Host' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Port' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Mode' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Read-Only' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Status' })).toBeInTheDocument()

    expect(screen.getByText('Local Redis')).toBeInTheDocument()
    expect(screen.getByText('localhost')).toBeInTheDocument()
    expect(screen.getByText('6379')).toBeInTheDocument()
    expect(screen.getByText('No')).toBeInTheDocument()

    expect(screen.getByText('Read-Only Redis')).toBeInTheDocument()
    expect(screen.getByText('replica.local')).toBeInTheDocument()
    expect(screen.getByText('6380')).toBeInTheDocument()
    expect(screen.getByText('Yes')).toBeInTheDocument()

    expect(screen.getAllByText('STANDALONE')).toHaveLength(2)
    expect(screen.getAllByText('CONNECTED')).toHaveLength(2)
    expect(screen.getByRole('button', { name: 'Refresh All' })).toBeInTheDocument()
  })

  it('givenLoadedInstances_whenRefreshAllSucceeds_thenTriggersRefetchAndAddsSuccessToast', async () => {
    const user = userEvent.setup()
    const refetch = vi.fn().mockResolvedValue({ isError: false })
    vi.mocked(useInstances).mockReturnValue({
      data: [
        {
          id: 'local-redis',
          name: 'Local Redis',
          host: 'localhost',
          port: 6379,
          status: 'CONNECTED',
          mode: 'STANDALONE',
          readOnly: false,
        },
      ],
      isLoading: false,
      isError: false,
      refetch,
    } as unknown as ReturnType<typeof useInstances>)

    render(<InstancesList />)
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
      data: [
        {
          id: 'local-redis',
          name: 'Local Redis',
          host: 'localhost',
          port: 6379,
          status: 'CONNECTED',
          mode: 'STANDALONE',
          readOnly: false,
        },
      ],
      isLoading: false,
      isError: false,
      refetch,
    } as unknown as ReturnType<typeof useInstances>)

    render(<InstancesList />)
    await user.click(screen.getByRole('button', { name: 'Refresh All' }))

    expect(refetch).toHaveBeenCalled()
    expect(useUiStore.getState().toasts).toHaveLength(1)
    expect(useUiStore.getState().toasts[0].message).toBe('Failed to refresh instance connections')
    expect(useUiStore.getState().toasts[0].variant).toBe('error')
  })

  it('givenNoInstancesConfiguredWithEmptyArray_whenRendered_thenShowsEmptyStateMessage', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: [] as InstanceSummary[],
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    render(<InstancesList />)

    expect(screen.getByText('No instances configured.')).toBeInTheDocument()
  })

  it('givenUndefinedInstancesData_whenRendered_thenShowsEmptyStateMessage', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstances>)

    render(<InstancesList />)

    expect(screen.getByText('No instances configured.')).toBeInTheDocument()
  })
})
