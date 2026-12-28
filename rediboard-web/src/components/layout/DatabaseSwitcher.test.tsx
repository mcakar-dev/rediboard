import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { RedisInfoResponse } from '@/api/types'
import { DEFAULT_INFO_SECTION, useInstanceInfo } from '@/hooks/useMonitoring'
import { useInstanceStore } from '@/stores/instanceStore'
import { DATABASE_INFO_STALE_TIME_MS, DatabaseSwitcher } from './DatabaseSwitcher'

vi.mock('@/hooks/useMonitoring', () => ({
  DEFAULT_INFO_SECTION: 'all',
  useInstanceInfo: vi.fn(),
}))

function LocationDisplay() {
  const location = useLocation()
  return <div data-testid="current-location">{location.pathname}</div>
}

function renderSwitcher(options?: { disabled?: boolean; initialPath?: string }) {
  return render(
    <MemoryRouter initialEntries={[options?.initialPath ?? '/instances']}>
      <DatabaseSwitcher disabled={options?.disabled ?? false} />
      <LocationDisplay />
    </MemoryRouter>,
  )
}

describe('DatabaseSwitcher', () => {
  beforeEach(() => {
    localStorage.clear()
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 0 })
    vi.mocked(useInstanceInfo).mockReturnValue({
      data: undefined,
      isFetching: false,
    } as unknown as ReturnType<typeof useInstanceInfo>)
  })

  it('givenDisabled_whenRendered_thenShowsDisabledTriggerAndDoesNotFetchWhileClosed', () => {
    renderSwitcher({ disabled: true })

    expect(screen.getByRole('button', { name: 'Active database' })).toBeDisabled()
    expect(useInstanceInfo).toHaveBeenCalledWith(
      null,
      DEFAULT_INFO_SECTION,
      DATABASE_INFO_STALE_TIME_MS,
    )
  })

  it('givenPopoverOpened_whenFetchingInfo_thenShowsLoadingAndLaterRendersPopulatedCounts', async () => {
    const user = userEvent.setup()
    vi.mocked(useInstanceInfo).mockReturnValue({
      data: undefined,
      isFetching: true,
    } as unknown as ReturnType<typeof useInstanceInfo>)

    const { rerender } = renderSwitcher()
    await user.click(screen.getByRole('button', { name: 'Active database' }))

    expect(useInstanceInfo).toHaveBeenLastCalledWith(
      'local-redis',
      DEFAULT_INFO_SECTION,
      DATABASE_INFO_STALE_TIME_MS,
    )
    expect(screen.getByText('Loading…')).toBeInTheDocument()

    vi.mocked(useInstanceInfo).mockReturnValue({
      data: {
        keyspace: {
          db1: { keys: 42, expires: 5, avgTtl: 1000 },
          db3: { keys: 0, expires: 0, avgTtl: 0 },
        },
      } as unknown as RedisInfoResponse,
      isFetching: false,
    } as unknown as ReturnType<typeof useInstanceInfo>)

    rerender(
      <MemoryRouter initialEntries={['/instances']}>
        <DatabaseSwitcher disabled={false} />
        <LocationDisplay />
      </MemoryRouter>,
    )

    expect(screen.queryByText('Loading…')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'DB 0' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('button', { name: 'DB 1 (42 keys)' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /^DB 1\b/ })).toHaveTextContent('DB 1')
    expect(screen.getByRole('button', { name: 'DB 15' })).toBeInTheDocument()
  })

  it('givenKeyBrowserRoute_whenDatabaseSelected_thenUpdatesStoreAndNavigates', async () => {
    const user = userEvent.setup()
    renderSwitcher({ initialPath: '/instances/local-redis/databases/0/keys' })

    await user.click(screen.getByRole('button', { name: 'Active database' }))
    await user.click(screen.getByRole('button', { name: 'DB 5' }))

    expect(useInstanceStore.getState().activeDatabase).toBe(5)
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/local-redis/databases/5/keys',
    )
  })

  it('givenNoActiveInstance_whenDatabaseSelected_thenUpdatesStoreWithoutNavigating', async () => {
    const user = userEvent.setup()
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    renderSwitcher({ initialPath: '/keys' })

    await user.click(screen.getByRole('button', { name: 'Active database' }))
    await user.click(screen.getByRole('button', { name: 'DB 4' }))

    expect(useInstanceStore.getState().activeDatabase).toBe(4)
    expect(screen.getByTestId('current-location')).toHaveTextContent('/keys')
  })

  it('givenDashboardRoute_whenDatabaseSelected_thenUpdatesStoreAndStaysOnDashboard', async () => {
    const user = userEvent.setup()
    renderSwitcher({ initialPath: '/instances/local-redis/dashboard' })

    await user.click(screen.getByRole('button', { name: 'Active database' }))
    await user.click(screen.getByRole('button', { name: 'DB 2' }))

    expect(useInstanceStore.getState().activeDatabase).toBe(2)
    expect(screen.getByTestId('current-location')).toHaveTextContent(
      '/instances/local-redis/dashboard',
    )
  })
})
