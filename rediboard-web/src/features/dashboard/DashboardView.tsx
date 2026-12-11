import { useEffect, useMemo } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useInstances } from '@/hooks/useInstances'
import {
  type MetricsStreamStatus,
  useInstanceInfo,
  useInstanceMetricsStream,
} from '@/hooks/useMonitoring'
import { useInstanceStore } from '@/stores/instanceStore'
import { KeyspaceTable } from './KeyspaceTable'
import { MetricsTimeSeriesChart } from './MetricsTimeSeriesChart'
import { formatBytesShort, formatUptime } from './dashboardFormatters'

const PERCENT_MULTIPLIER = 100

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

export function DashboardView() {
  const { instanceId: routeInstanceId } = useParams<{ instanceId?: string }>()
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const setActiveInstanceId = useInstanceStore((state) => state.setActiveInstanceId)
  const { data: instances } = useInstances()

  useEffect(() => {
    const currentInstanceId = useInstanceStore.getState().activeInstanceId
    if (routeInstanceId && routeInstanceId !== currentInstanceId) {
      setActiveInstanceId(routeInstanceId)
    }
  }, [routeInstanceId, setActiveInstanceId])

  const resolvedInstanceId = routeInstanceId ?? activeInstanceId
  const activeInstance = instances?.find((instance) => instance.id === resolvedInstanceId)
  const { data: info, isLoading, isError, refetch } = useInstanceInfo(resolvedInstanceId)
  const { status: streamStatus, history, latestSnapshot } = useInstanceMetricsStream(resolvedInstanceId)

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
      <div className="rounded-lg border bg-white p-8 text-center dark:border-neutral-700 dark:bg-neutral-900">
        <h2 className="text-lg font-semibold text-neutral-900 dark:text-neutral-100">
          No Redis Instance Selected
        </h2>
        <p className="mt-1 text-sm text-neutral-500 dark:text-neutral-400">
          Select an instance in the header or from the Instances page to view live metrics.
        </p>
        <Link
          to="/instances"
          className="mt-4 inline-block rounded bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700"
        >
          Go to Instances
        </Link>
      </div>
    )
  }

  if (isLoading) {
    return <p className="p-4 text-sm text-neutral-500">Loading instance metrics…</p>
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
          className="mt-2 rounded bg-red-600 px-3 py-1 text-xs font-medium text-white hover:bg-red-700"
        >
          Retry
        </button>
      </div>
    )
  }

  const usedMemoryHuman = latestSnapshot?.usedMemoryHuman ?? info.usedMemoryHuman
  const totalKeys = latestSnapshot?.totalKeys ?? info.totalKeys
  const connectedClients = latestSnapshot?.connectedClients ?? info.connectedClients
  const opsPerSec = latestSnapshot?.opsPerSec ?? info.opsPerSec
  const hitRate = latestSnapshot?.hitRate ?? info.hitRate
  const uptimeSeconds = latestSnapshot?.uptimeSeconds ?? info.uptimeSeconds
  const keyspace = latestSnapshot?.keyspace ?? info.keyspace
  const streamBadge = getStreamBadgeProps(streamStatus)

  const kpiCards = [
    {
      label: 'Used Memory',
      value: usedMemoryHuman,
      detail: `Max: ${info.maxMemoryHuman} (${info.maxMemoryPolicy})`,
    },
    {
      label: 'Total Keys',
      value: totalKeys.toLocaleString(),
      detail: `${Object.keys(keyspace).length} active database(s)`,
    },
    {
      label: 'Connected Clients',
      value: connectedClients.toLocaleString(),
      detail: `Mode: ${info.mode}`,
    },
    {
      label: 'Ops / sec',
      value: opsPerSec.toLocaleString(),
      detail: 'Instantaneous throughput',
    },
    {
      label: 'Cache Hit Rate',
      value: `${(hitRate * PERCENT_MULTIPLIER).toFixed(1)}%`,
      detail: `${info.keyspaceHits.toLocaleString()} hits / ${info.keyspaceMisses.toLocaleString()} misses`,
    },
    {
      label: 'Uptime',
      value: formatUptime(uptimeSeconds),
      detail: `Redis ${info.version}`,
    },
  ]

  return (
    <div className="min-h-0 flex-1 space-y-6 overflow-y-auto pr-1">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-bold text-neutral-900 dark:text-neutral-100">
            Dashboard — {activeInstance?.name ?? resolvedInstanceId}
          </h2>
          <p className="text-xs text-neutral-500 dark:text-neutral-400">
            Redis {info.version} ({info.mode}) · {info.os}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <span className={`rounded-full px-2.5 py-1 text-xs font-medium ${streamBadge.className}`}>
            {streamBadge.label}
          </span>
          <button
            type="button"
            onClick={() => void refetch()}
            className="rounded border px-3 py-1.5 text-xs font-medium hover:bg-neutral-100 dark:border-neutral-700 dark:hover:bg-neutral-800"
          >
            Refresh INFO
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {kpiCards.map((card) => (
          <div
            key={card.label}
            className="rounded-lg border bg-white p-4 shadow-xs dark:border-neutral-700 dark:bg-neutral-900"
          >
            <p className="text-xs font-medium uppercase text-neutral-500 dark:text-neutral-400">
              {card.label}
            </p>
            <p className="mt-1 font-mono text-2xl font-bold text-neutral-900 dark:text-neutral-100">
              {card.value}
            </p>
            <p className="mt-1 text-xs text-neutral-500 dark:text-neutral-400">{card.detail}</p>
          </div>
        ))}
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <MetricsTimeSeriesChart
          title="Throughput (Ops/sec)"
          subtitle="Live command execution rate"
          points={opsPoints}
          strokeClassName="stroke-emerald-600 dark:stroke-emerald-400"
          fillClassName="fill-emerald-500/10"
          formatValue={(val) => `${val.toLocaleString()} ops/s`}
        />
        <MetricsTimeSeriesChart
          title="Memory Usage"
          subtitle="Live allocated Redis memory"
          points={memoryPoints}
          strokeClassName="stroke-blue-600 dark:stroke-blue-400"
          fillClassName="fill-blue-500/10"
          formatValue={formatBytesShort}
        />
      </div>

      <KeyspaceTable instanceId={resolvedInstanceId} keyspace={keyspace} />
    </div>
  )
}
