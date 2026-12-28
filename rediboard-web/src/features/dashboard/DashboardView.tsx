import { useMemo } from 'react'
import { KeyRound, Lock, RefreshCw, Server, Terminal } from 'lucide-react'
import { Link } from 'react-router-dom'
import { EmptyState } from '@/components/common/EmptyState'
import { LoadingState } from '@/components/common/LoadingState'
import {
  type MetricsStreamStatus,
  useInstanceInfo,
  useInstanceMetricsStream,
} from '@/hooks/useMonitoring'
import { useResolvedInstanceRoute } from '@/hooks/useResolvedInstanceRoute'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import { buildCliPath, buildKeyBrowserPath } from '@/lib/instanceNavigation'
import { useInstanceStore } from '@/stores/instanceStore'
import { KeyspaceTable } from './KeyspaceTable'
import { MetricsTimeSeriesChart } from './MetricsTimeSeriesChart'
import { formatBytesShort, formatUptime } from './dashboardFormatters'

const PERCENT_MULTIPLIER = 100
const MEMORY_WARNING_PERCENT = 75
const MEMORY_CRITICAL_PERCENT = 90

function getStreamBadgeProps(status: MetricsStreamStatus): { label: string; className: string } {
  if (status === 'LIVE') {
    return {
      label: 'Live',
      className: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-900/40 dark:text-emerald-300',
    }
  }
  if (status === 'ERROR') {
    return {
      label: 'Stream Disconnected',
      className: 'bg-red-100 text-red-800 dark:bg-red-900/40 dark:text-red-300',
    }
  }
  return {
    label: 'Connecting…',
    className: 'bg-amber-100 text-amber-800 dark:bg-amber-900/40 dark:text-amber-300',
  }
}

function getMemoryBarClass(percent: number): string {
  if (percent >= MEMORY_CRITICAL_PERCENT) {
    return 'bg-red-500'
  }
  if (percent >= MEMORY_WARNING_PERCENT) {
    return 'bg-amber-500'
  }
  return 'bg-emerald-500'
}

export function DashboardView() {
  const { resolvedInstanceId, activeInstance, isReadOnly } = useResolvedInstanceRoute({
    includeDatabase: false,
  })
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)
  const { data: systemConfig, isError: isConfigError } = useSystemConfig()
  const cliEnabled = !isConfigError && (systemConfig?.cliEnabled ?? true)
  const { data: info, isLoading, isError, refetch } = useInstanceInfo(resolvedInstanceId)
  const { status: streamStatus, history, latestSnapshot } =
    useInstanceMetricsStream(resolvedInstanceId)

  const opsPoints = useMemo(
    () => history.map((item) => ({ timestamp: item.timestamp, value: item.opsPerSec })),
    [history],
  )
  const memoryPoints = useMemo(
    () => history.map((item) => ({ timestamp: item.timestamp, value: item.usedMemory })),
    [history],
  )

  if (!resolvedInstanceId) {
    return (
      <EmptyState
        icon={<Server className="h-5 w-5" />}
        title="No Redis Instance Selected"
        description="Select an instance in the header or from the Instances page to view live metrics."
        action={
          <Link
            to="/instances"
            className="inline-block rounded-md bg-red-600 px-4 py-2 text-xs font-medium text-white hover:bg-red-700"
          >
            Go to Instances
          </Link>
        }
      />
    )
  }

  if (isLoading) {
    return <LoadingState message="Loading instance metrics…" />
  }

  if (isError || !info) {
    return (
      <div
        role="alert"
        className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700 dark:border-red-800 dark:bg-red-950/40 dark:text-red-300"
      >
        <p>Failed to load Redis INFO metrics for {resolvedInstanceId}.</p>
        <button
          type="button"
          onClick={() => void refetch()}
          className="mt-2 rounded-md bg-red-600 px-3 py-1 text-xs font-medium text-white hover:bg-red-700"
        >
          Retry
        </button>
      </div>
    )
  }

  const usedMemoryBytes = latestSnapshot?.usedMemory ?? info.usedMemory
  const usedMemoryHuman = latestSnapshot?.usedMemoryHuman ?? info.usedMemoryHuman
  const totalKeys = latestSnapshot?.totalKeys ?? info.totalKeys
  const connectedClients = latestSnapshot?.connectedClients ?? info.connectedClients
  const opsPerSec = latestSnapshot?.opsPerSec ?? info.opsPerSec
  const hitRate = latestSnapshot?.hitRate ?? info.hitRate
  const uptimeSeconds = latestSnapshot?.uptimeSeconds ?? info.uptimeSeconds
  const keyspace = latestSnapshot?.keyspace ?? info.keyspace
  const streamBadge = getStreamBadgeProps(streamStatus)
  const memoryPercent =
    info.maxMemory > 0
      ? Math.min(100, Math.max(0, Math.round((usedMemoryBytes / info.maxMemory) * 100)))
      : null

  const kpiCards = [
    {
      label: 'Used Memory',
      value: usedMemoryHuman,
      detail: `Max: ${info.maxMemoryHuman} (${info.maxMemoryPolicy})`,
      progressPercent: memoryPercent,
    },
    { label: 'Total Keys', value: totalKeys.toLocaleString(), detail: `${Object.keys(keyspace).length} active database(s)` },
    { label: 'Connected Clients', value: connectedClients.toLocaleString(), detail: `Mode: ${info.mode}` },
    { label: 'Ops / sec', value: opsPerSec.toLocaleString(), detail: 'Instantaneous throughput' },
    {
      label: 'Cache Hit Rate',
      value: `${(hitRate * PERCENT_MULTIPLIER).toFixed(1)}%`,
      detail: `${info.keyspaceHits.toLocaleString()} hits / ${info.keyspaceMisses.toLocaleString()} misses`,
    },
    { label: 'Uptime', value: formatUptime(uptimeSeconds), detail: `Redis ${info.version}` },
  ]

  return (
    <div className="min-h-0 flex-1 space-y-5 overflow-y-auto pr-1">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h2 className="text-xl font-bold text-neutral-900 dark:text-neutral-100">
              Dashboard — {activeInstance?.name ?? resolvedInstanceId}
            </h2>
            {isReadOnly && (
              <span className="inline-flex items-center gap-1 rounded-full bg-amber-100 px-2 py-0.5 text-[10px] font-semibold uppercase text-amber-800 dark:bg-amber-900/50 dark:text-amber-300">
                <Lock aria-hidden="true" className="h-2.5 w-2.5" />
                Read-Only
              </span>
            )}
          </div>
          <p className="text-xs text-neutral-500 dark:text-neutral-400">
            {activeInstance ? `${activeInstance.host}:${activeInstance.port} · ` : ''}
            Redis {info.version} ({info.mode}) · {info.os}
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <span className={`rounded-full px-2.5 py-1 text-xs font-medium ${streamBadge.className}`}>
            {streamBadge.label}
          </span>
          <Link
            to={buildKeyBrowserPath(resolvedInstanceId, activeDatabase)}
            className="inline-flex items-center gap-1.5 rounded-md border border-neutral-300 bg-white px-2.5 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            <KeyRound aria-hidden="true" className="h-3.5 w-3.5" />
            Browse Keys
          </Link>
          {cliEnabled && (
            <Link
              to={buildCliPath(resolvedInstanceId, activeDatabase)}
              className="inline-flex items-center gap-1.5 rounded-md border border-neutral-300 bg-white px-2.5 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-300 dark:hover:bg-neutral-800"
            >
              <Terminal aria-hidden="true" className="h-3.5 w-3.5" />
              Open CLI
            </Link>
          )}
          <button
            type="button"
            onClick={() => void refetch()}
            className="inline-flex items-center gap-1.5 rounded-md border border-neutral-300 bg-white px-3 py-1.5 text-xs font-medium hover:bg-neutral-50 dark:border-neutral-700 dark:bg-neutral-900 dark:hover:bg-neutral-800"
          >
            <RefreshCw aria-hidden="true" className="h-3.5 w-3.5" />
            Refresh INFO
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {kpiCards.map((card) => (
          <div key={card.label} className="rounded-lg border border-neutral-200 bg-white p-4 shadow-2xs dark:border-neutral-800 dark:bg-neutral-900">
            <p className="text-xs font-medium uppercase tracking-wide text-neutral-500 dark:text-neutral-400">
              {card.label}
            </p>
            <p className="mt-1 font-mono text-2xl font-bold text-neutral-900 dark:text-neutral-100">
              {card.value}
            </p>
            {card.progressPercent !== undefined && card.progressPercent !== null && (
              <div className="mt-2 space-y-1">
                <div
                  role="progressbar"
                  aria-label="Memory utilization"
                  aria-valuenow={card.progressPercent}
                  aria-valuemin={0}
                  aria-valuemax={100}
                  className="h-1.5 w-full overflow-hidden rounded-full bg-neutral-200 dark:bg-neutral-800"
                >
                  <div
                    className={`h-full transition-all ${getMemoryBarClass(card.progressPercent)}`}
                    style={{ width: `${card.progressPercent}%` }}
                  />
                </div>
                <p className="text-[11px] font-medium text-neutral-500 dark:text-neutral-400">
                  {`${card.progressPercent}% of maxmemory`}
                </p>
              </div>
            )}
            <p className="mt-1 text-xs text-neutral-500 dark:text-neutral-400">{card.detail}</p>
          </div>
        ))}
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <MetricsTimeSeriesChart title="Throughput (Ops/sec)" subtitle="Live command execution rate" points={opsPoints} strokeClassName="stroke-emerald-600 dark:stroke-emerald-400" fillClassName="fill-emerald-500/10" formatValue={(val) => `${val.toLocaleString()} ops/s`} />
        <MetricsTimeSeriesChart title="Memory Usage" subtitle="Live allocated Redis memory" points={memoryPoints} strokeClassName="stroke-blue-600 dark:stroke-blue-400" fillClassName="fill-blue-500/10" formatValue={formatBytesShort} />
      </div>

      <KeyspaceTable instanceId={resolvedInstanceId} keyspace={keyspace} />
    </div>
  )
}
