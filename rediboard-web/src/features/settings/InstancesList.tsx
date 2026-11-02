import { useCallback, useMemo } from 'react'
import { testInstanceConnection } from '@/api/instances'
import type { InstanceSummary } from '@/api/types'
import { DataTable } from '@/components/data-table/DataTable'
import { useInstances } from '@/hooks/useInstances'
import { useUiStore } from '@/stores/uiStore'
import { createInstanceColumns } from './instanceColumns'

export function InstancesList() {
  const { data, isLoading, isError, refetch } = useInstances()
  const addToast = useUiStore((state) => state.addToast)

  const handleTestConnection = useCallback(
    async (instance: InstanceSummary) => {
      try {
        const result = await testInstanceConnection(instance.id)
        addToast(`Connected in ${result.latencyMs}ms — Redis ${result.version}`, 'success')
      } catch (error) {
        const message = error instanceof Error ? error.message : 'Connection test failed'
        addToast(message, 'error')
      }
    },
    [addToast],
  )

  const columns = useMemo(() => createInstanceColumns(handleTestConnection), [handleTestConnection])

  if (isLoading) {
    return <p>Loading instances…</p>
  }

  if (isError) {
    return (
      <div role="alert" className="space-y-3">
        <p>Failed to load instances.</p>
        <button
          type="button"
          onClick={() => refetch()}
          className="rounded bg-neutral-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
        >
          Retry
        </button>
      </div>
    )
  }

  if (!data || data.length === 0) {
    return <p>No instances configured.</p>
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
      <div className="flex shrink-0 justify-end">
        <button
          type="button"
          onClick={handleRefreshAll}
          className="rounded border border-neutral-300 px-3 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
        >
          Refresh All
        </button>
      </div>
      <div className="min-h-0 flex-1 overflow-y-auto">
        <DataTable columns={columns} data={data} />
      </div>
    </div>
  )
}
