import { Link } from 'react-router-dom'
import { useResolvedInstanceRoute } from '@/hooks/useResolvedInstanceRoute'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import { CliWorkspace } from './CliWorkspace'

export { MAX_TRANSCRIPT_ENTRIES } from './CliWorkspace'

export function CliConsoleView() {
  const { resolvedInstanceId, resolvedDatabase, activeInstance, isReadOnly } =
    useResolvedInstanceRoute()
  const {
    data: systemConfig,
    isPending: isConfigPending,
    isError: isConfigError,
    refetch: refetchConfig,
  } = useSystemConfig()

  if (isConfigPending) {
    return (
      <div className="rounded-lg border bg-white p-8 text-center dark:border-neutral-700 dark:bg-neutral-900">
        <p className="text-sm text-neutral-500">Loading CLI configuration…</p>
      </div>
    )
  }

  if (isConfigError) {
    return (
      <div
        role="alert"
        className="rounded-lg border border-red-200 bg-red-50 p-6 text-center text-sm text-red-700 dark:border-red-800 dark:bg-red-950/40 dark:text-red-300"
      >
        <p className="font-medium">Failed to load CLI configuration.</p>
        <button
          type="button"
          onClick={() => void refetchConfig()}
          className="mt-3 rounded bg-red-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-red-700"
        >
          Retry
        </button>
      </div>
    )
  }

  if (!systemConfig.cliEnabled) {
    return (
      <div className="rounded-lg border bg-white p-8 text-center dark:border-neutral-700 dark:bg-neutral-900">
        <h2 className="text-lg font-semibold">CLI Console Disabled</h2>
        <p className="mt-1 text-sm text-neutral-500">
          The CLI console has been disabled by the server configuration.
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

  if (!resolvedInstanceId) {
    return (
      <div className="rounded-lg border bg-white p-8 text-center dark:border-neutral-700 dark:bg-neutral-900">
        <h2 className="text-lg font-semibold">No Redis Instance Selected</h2>
        <p className="mt-1 text-sm text-neutral-500">
          Select an instance in the header or from the Instances page to open the CLI console.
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

  const promptLabel = `${activeInstance ? `${activeInstance.host}:${activeInstance.port}` : resolvedInstanceId}[db${resolvedDatabase}]`

  return (
    <CliWorkspace
      key={`${resolvedInstanceId}:${resolvedDatabase}`}
      activeInstanceId={resolvedInstanceId}
      activeDatabase={resolvedDatabase}
      promptLabel={promptLabel}
      isReadOnly={isReadOnly}
    />
  )
}
