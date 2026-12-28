import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { InstanceSummary, MetricsSnapshot, RedisInfoResponse } from '@/api/types'
import { useInstances } from '@/hooks/useInstances'
import { useInstanceInfo, useInstanceMetricsStream } from '@/hooks/useMonitoring'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import { useInstanceStore } from '@/stores/instanceStore'
import { DashboardView } from './DashboardView'
import { formatBytesShort, formatUptime } from './dashboardFormatters'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

vi.mock('@/hooks/useSystemConfig', () => ({
  useSystemConfig: vi.fn(),
}))

vi.mock('@/hooks/useMonitoring', () => ({
  useInstanceInfo: vi.fn(),
  useInstanceMetricsStream: vi.fn(),
}))

const SAMPLE_INSTANCE: InstanceSummary = {
  id: 'local-redis',
  name: 'Local Redis',
  host: 'localhost',
  port: 6379,
  status: 'CONNECTED',
  mode: 'STANDALONE',
  readOnly: false,
}

const SAMPLE_INFO: RedisInfoResponse = {
  instanceId: 'local-redis',
  timestamp: '2026-11-04T19:00:00Z',
  version: '7.2.4',
  mode: 'standalone',
  os: 'Linux 6.1',
  uptimeSeconds: 90061,
  connectedClients: 18,
  usedMemory: 13107200,
  usedMemoryHuman: '12.50M',
  usedMemoryPeak: 16777216,
  maxMemory: 268435456,
  maxMemoryHuman: '256.00M',
  maxMemoryPolicy: 'allkeys-lru',
  opsPerSec: 320,
  keyspaceHits: 950,
  keyspaceMisses: 50,
  hitRate: 0.95,
  totalKeys: 1500,
  keyspace: {
    db0: { keys: 1500, expires: 200, avgTtl: 3600 },
  },
  sections: {},
}

function renderDashboard(initialEntry = '/dashboard') {
  return render(
    <MemoryRouter initialEntries={[initialEntry]}>
      <Routes>
        <Route path="/dashboard" element={<DashboardView />} />
        <Route path="/instances/:instanceId/dashboard" element={<DashboardView />} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('DashboardView', () => {
  beforeEach(() => {
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 0 })
    vi.mocked(useInstances).mockReturnValue({
      data: [SAMPLE_INSTANCE],
    } as ReturnType<typeof useInstances>)
    vi.mocked(useSystemConfig).mockReturnValue({
      data: { cliEnabled: true, version: '0.2.0' },
      isError: false,
    } as unknown as ReturnType<typeof useSystemConfig>)
  })

  it('givenFormatHelpers_whenCalledWithVariousSizesAndDurations_thenFormatsExpectedStrings', () => {
    expect(formatUptime(45)).toBe('0m 45s')
    expect(formatUptime(3665)).toBe('1h 1m 5s')
    expect(formatUptime(90061)).toBe('1d 1h 1m')

    expect(formatBytesShort(2048)).toBe('2.0 KB')
    expect(formatBytesShort(2097152)).toBe('2.00 MB')
  })

  it('givenNoActiveInstance_whenRendered_thenPromptsToSelectInstance', () => {
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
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

    renderDashboard('/dashboard')

    expect(screen.getByText('No Redis Instance Selected')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Go to Instances' })).toHaveAttribute(
      'href',
      '/instances',
    )
  })

  it('givenLoadingOrErrorStates_whenRendered_thenShowsLoadingOrRetryAlert', async () => {
    const user = userEvent.setup()
    const refetchMock = vi.fn()

    vi.mocked(useInstanceInfo).mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
      refetch: refetchMock,
    } as unknown as ReturnType<typeof useInstanceInfo>)
    vi.mocked(useInstanceMetricsStream).mockReturnValue({
      status: 'CONNECTING',
      history: [],
      latestSnapshot: null,
    })

    const { unmount } = renderDashboard('/instances/local-redis/dashboard')
    expect(screen.getByText('Loading instance metrics…')).toBeInTheDocument()
    unmount()

    vi.mocked(useInstanceInfo).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: true,
      refetch: refetchMock,
    } as unknown as ReturnType<typeof useInstanceInfo>)

    renderDashboard('/instances/local-redis/dashboard')
    expect(screen.getByRole('alert')).toHaveTextContent(
      'Failed to load Redis INFO metrics for local-redis.',
    )

    await user.click(screen.getByRole('button', { name: 'Retry' }))
    expect(refetchMock).toHaveBeenCalledTimes(1)
  })

  it('givenInfoAndLiveWebSocketSnapshots_whenRendered_thenDisplaysKpiCardsChartsKeyspaceAndSyncsRouteInstance', async () => {
    const user = userEvent.setup()
    const refetchMock = vi.fn()
    useInstanceStore.setState({ activeInstanceId: 'other-redis', activeDatabase: 0 })

    const liveSnapshot: MetricsSnapshot = {
      timestamp: '2026-11-04T19:00:02Z',
      uptimeSeconds: 90063,
      connectedClients: 24,
      usedMemory: 14680064,
      usedMemoryHuman: '14.00M',
      opsPerSec: 480,
      hitRate: 0.965,
      totalKeys: 1620,
      keyspace: {
        db0: { keys: 1620, expires: 210, avgTtl: 3500 },
      },
    }

    vi.mocked(useInstanceInfo).mockReturnValue({
      data: SAMPLE_INFO,
      isLoading: false,
      isError: false,
      refetch: refetchMock,
    } as unknown as ReturnType<typeof useInstanceInfo>)
    vi.mocked(useInstanceMetricsStream).mockReturnValue({
      status: 'LIVE',
      history: [liveSnapshot],
      latestSnapshot: liveSnapshot,
    })

    const { rerender } = renderDashboard('/instances/local-redis/dashboard')

    expect(useInstanceStore.getState().activeInstanceId).toBe('local-redis')
    expect(screen.getByText('Dashboard — Local Redis')).toBeInTheDocument()
    expect(screen.getByText('Live')).toBeInTheDocument()
    expect(screen.getByText('Live command execution rate')).toBeInTheDocument()
    expect(screen.getByText('Live allocated Redis memory')).toBeInTheDocument()
    expect(screen.getByText('14.00M')).toBeInTheDocument()
    expect(screen.getAllByText('1,620')).toHaveLength(2)
    expect(screen.getByText('24')).toBeInTheDocument()
    expect(screen.getByText('480')).toBeInTheDocument()
    expect(screen.getByText('96.5%')).toBeInTheDocument()
    expect(screen.getByText('DB0')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Refresh INFO' }))
    expect(refetchMock).toHaveBeenCalledTimes(1)

    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
    } as ReturnType<typeof useInstances>)
    vi.mocked(useInstanceMetricsStream).mockReturnValue({
      status: 'ERROR',
      history: [],
      latestSnapshot: null,
    })

    rerender(
      <MemoryRouter initialEntries={['/instances/local-redis/dashboard']}>
        <Routes>
          <Route path="/instances/:instanceId/dashboard" element={<DashboardView />} />
        </Routes>
      </MemoryRouter>,
    )

    expect(screen.getByText('Dashboard — local-redis')).toBeInTheDocument()
    expect(screen.getByText('Stream Disconnected')).toBeInTheDocument()
    expect(screen.getByText('12.50M')).toBeInTheDocument()

    vi.mocked(useInstanceMetricsStream).mockReturnValue({
      status: 'CONNECTING',
      history: [],
      latestSnapshot: null,
    })
    rerender(
      <MemoryRouter initialEntries={['/instances/local-redis/dashboard']}>
        <Routes>
          <Route path="/instances/:instanceId/dashboard" element={<DashboardView />} />
        </Routes>
      </MemoryRouter>,
    )
    expect(screen.getByText('Connecting…')).toBeInTheDocument()
  })

  it('givenReadOnlyInstanceMemoryThresholdsAndCliGating_whenRendered_thenShowsBadgesBarsAndLinks', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: [{ ...SAMPLE_INSTANCE, readOnly: true }],
    } as ReturnType<typeof useInstances>)
    vi.mocked(useSystemConfig).mockReturnValue({
      data: undefined,
      isError: false,
    } as unknown as ReturnType<typeof useSystemConfig>)
    vi.mocked(useInstanceMetricsStream).mockReturnValue({
      status: 'LIVE',
      history: [],
      latestSnapshot: null,
    })

    vi.mocked(useInstanceInfo).mockReturnValue({
      data: { ...SAMPLE_INFO, usedMemory: 200, maxMemory: 250 },
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstanceInfo>)
    const { rerender } = renderDashboard('/instances/local-redis/dashboard')
    expect(screen.getByText('Read-Only')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Browse Keys' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Open CLI' })).toBeInTheDocument()
    expect(screen.getByRole('progressbar', { name: 'Memory utilization' })).toHaveAttribute(
      'aria-valuenow',
      '80',
    )

    vi.mocked(useInstanceInfo).mockReturnValue({
      data: { ...SAMPLE_INFO, usedMemory: 240, maxMemory: 250 },
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstanceInfo>)
    rerender(
      <MemoryRouter initialEntries={['/instances/local-redis/dashboard']}>
        <Routes>
          <Route path="/instances/:instanceId/dashboard" element={<DashboardView />} />
        </Routes>
      </MemoryRouter>,
    )
    expect(screen.getByRole('progressbar', { name: 'Memory utilization' })).toHaveAttribute(
      'aria-valuenow',
      '96',
    )

    vi.mocked(useSystemConfig).mockReturnValue({
      data: { cliEnabled: false, version: '0.2.0' },
      isError: false,
    } as unknown as ReturnType<typeof useSystemConfig>)
    vi.mocked(useInstanceInfo).mockReturnValue({
      data: { ...SAMPLE_INFO, maxMemory: 0 },
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useInstanceInfo>)
    rerender(
      <MemoryRouter initialEntries={['/instances/local-redis/dashboard']}>
        <Routes>
          <Route path="/instances/:instanceId/dashboard" element={<DashboardView />} />
        </Routes>
      </MemoryRouter>,
    )
    expect(screen.queryByRole('link', { name: 'Open CLI' })).not.toBeInTheDocument()
    expect(screen.queryByRole('progressbar', { name: 'Memory utilization' })).not.toBeInTheDocument()
  })
})
