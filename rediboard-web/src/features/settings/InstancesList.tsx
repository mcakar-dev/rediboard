import { useCallback, useMemo, useState } from 'react'
import { RefreshCw, Server } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import { testInstanceConnection } from '@/api/instances'
import type { InstanceSummary } from '@/api/types'
import { EmptyState } from '@/components/common/EmptyState'
import { LoadingState } from '@/components/common/LoadingState'
import { DataTable } from '@/components/data-table/DataTable'
import { useInstances } from '@/hooks/useInstances'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import {
  buildCliPath,
  buildDashboardPath,
  buildKeyBrowserPath,
} from '@/lib/instanceNavigation'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { createInstanceColumns } from './instanceColumns'

export function InstancesList() {
  const navigate = useNavigate()
  const { data, isLoading, isError, refetch } = useInstances()
  const { data: systemConfig, isError: isConfigError } = useSystemConfig()
  const cliEnabled = !isConfigError && (systemConfig?.cliEnabled ?? true)
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)
  const setActiveInstanceId = useInstanceStore((state) => state.setActiveInstanceId)
  const addToast = useUiStore((state) => state.addToast)
  const [latenciesById, setLatenciesById] = useState<Record<string, number>>({})

  const handleOpenKeys = useCallback(
    (instance: InstanceSummary) => {
      setActiveInstanceId(instance.id)
      navigate(buildKeyBrowserPath(instance.id, activeDatabase))
    },
    [setActiveInstanceId, navigate, activeDatabase],
  )

  const handleOpenDashboard = useCallback(
    (instance: InstanceSummary) => {
      setActiveInstanceId(instance.id)
      navigate(buildDashboardPath(instance.id))
    },
    [setActiveInstanceId, navigate],
  )

  const handleOpenCli = useCallback(
    (instance: InstanceSummary) => {
      setActiveInstanceId(instance.id)
      navigate(buildCliPath(instance.id, activeDatabase))
    },
    [setActiveInstanceId, navigate, activeDatabase],
  )

  const handleTestConnection = useCallback(
    async (instance: InstanceSummary) => {
      try {
        const result = await testInstanceConnection(instance.id)
        setLatenciesById((previous) => ({ ...previous, [instance.id]: result.latencyMs }))
        addToast(`Connected in ${result.latencyMs}ms — Redis ${result.version}`, 'success')
      } catch (error) {
        const message = error instanceof Error ? error.message : 'Connection test failed'
        addToast(message, 'error')
      }
    },
    [addToast],
  )

  const columns = useMemo(
    () =>
      createInstanceColumns({
        activeInstanceId,
        cliEnabled,
        onOpenKeys: handleOpenKeys,
        onOpenDashboard: handleOpenDashboard,
        onOpenCli: handleOpenCli,
        onTestConnection: handleTestConnection,
      }),
    [
      activeInstanceId,
      cliEnabled,
      handleOpenKeys,
      handleOpenDashboard,
      handleOpenCli,
      handleTestConnection,
    ],
  )

  const tableMeta = useMemo(() => ({ latenciesById }), [latenciesById])

  const getRowClassName = useCallback(
    (row: InstanceSummary) =>
      row.id === activeInstanceId
        ? 'bg-red-50/50 hover:bg-red-50/80 dark:bg-red-950/20 dark:hover:bg-red-950/35'
        : '',
    [activeInstanceId],
  )

  if (isLoading) {
    return <LoadingState message="Loading instances…" />
  }

  if (isError) {
    return (
      <div
        role="alert"
        className="space-y-3 rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700 dark:border-red-800 dark:bg-red-950/40 dark:text-red-300"
      >
        <p>Failed to load instances.</p>
        <button
          type="button"
          onClick={() => refetch()}
          className="rounded-md bg-red-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-red-700"
        >
          Retry
        </button>
      </div>
    )
  }

  if (!data || data.length === 0) {
    return (
      <EmptyState
        icon={<Server className="h-5 w-5" />}
        title="No instances configured."
        description="Define Redis instances in your server configuration and restart RediBoard to begin."
      />
    )
  }

  const handleRefreshAll = async () => {
    const result = await refetch()
    if (result.isError) {
      addToast('Failed to refresh instance connections', 'error')
    } else {
      addToast('Instance connections refreshed', 'info')
    }
  }

  return (
    <div className="flex min-h-0 flex-1 flex-col gap-4 overflow-hidden">
      <div className="flex shrink-0 flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-bold text-neutral-900 dark:text-neutral-100">Instances</h2>
          <p className="text-xs text-neutral-500 dark:text-neutral-400">
            Select a Redis instance to browse keys, inspect metrics, or test connectivity
          </p>
        </div>
        <button
          type="button"
          onClick={handleRefreshAll}
          className="inline-flex items-center gap-1.5 rounded-md border border-neutral-300 bg-white px-3 py-1.5 text-xs font-medium text-neutral-700 shadow-2xs hover:bg-neutral-50 dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-300 dark:hover:bg-neutral-800"
        >
          <RefreshCw aria-hidden="true" className="h-3.5 w-3.5" />
          Refresh All
        </button>
      </div>
      <div className="min-h-0 flex-1 overflow-auto rounded-lg border border-neutral-200 bg-white shadow-2xs dark:border-neutral-800 dark:bg-neutral-900">
        <DataTable columns={columns} data={data} meta={tableMeta} getRowClassName={getRowClassName} />
      </div>
    </div>
  )
}
