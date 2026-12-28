import type { ColumnDef } from '@tanstack/react-table'
import { KeyRound, LayoutDashboard, Lock, Terminal } from 'lucide-react'
import { StatusBadge } from '@/components/common/StatusBadge'
import { dataTableFeatures } from '@/components/data-table/tableFeatures'
import type { InstanceSummary } from '@/api/types'
import { TestConnectionButton } from './TestConnectionButton'

export interface InstanceTableMeta {
  latenciesById?: Record<string, number>
}

export interface InstanceColumnsOptions {
  activeInstanceId: string | null
  cliEnabled: boolean
  onOpenKeys: (instance: InstanceSummary) => void
  onOpenDashboard: (instance: InstanceSummary) => void
  onOpenCli: (instance: InstanceSummary) => void
  onTestConnection: (instance: InstanceSummary) => Promise<void> | void
}

export function createInstanceColumns({
  activeInstanceId,
  cliEnabled,
  onOpenKeys,
  onOpenDashboard,
  onOpenCli,
  onTestConnection,
}: InstanceColumnsOptions): ColumnDef<typeof dataTableFeatures, InstanceSummary>[] {
  return [
    {
      accessorKey: 'name',
      header: 'Name',
      cell: (info) => {
        const instance = info.row.original
        const isActive = instance.id === activeInstanceId
        return (
          <div className="flex items-center gap-2 whitespace-nowrap">
            <button
              type="button"
              onClick={() => onOpenKeys(instance)}
              className="text-left font-semibold text-neutral-900 hover:text-red-600 hover:underline dark:text-neutral-100 dark:hover:text-red-400"
            >
              {instance.name}
            </button>
            {isActive && (
              <span className="rounded-full bg-red-100 px-2 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-red-700 dark:bg-red-950/60 dark:text-red-300">
                Active
              </span>
            )}
          </div>
        )
      },
    },
    {
      accessorKey: 'host',
      header: 'Host',
      cell: (info) => <span className="font-mono text-xs">{info.getValue<string>()}</span>,
    },
    {
      accessorKey: 'port',
      header: 'Port',
      cell: (info) => <span className="font-mono text-xs">{info.getValue<number>()}</span>,
    },
    {
      accessorKey: 'mode',
      header: 'Mode',
      cell: (info) => (
        <span className="rounded bg-neutral-100 px-1.5 py-0.5 font-mono text-[11px] font-medium text-neutral-700 dark:bg-neutral-800 dark:text-neutral-300">
          {info.getValue<string>()}
        </span>
      ),
    },
    {
      accessorKey: 'readOnly',
      header: 'Read-Only',
      cell: (info) =>
        info.getValue<boolean>() ? (
          <span className="inline-flex items-center gap-1 rounded bg-amber-100 px-2 py-0.5 text-[11px] font-medium text-amber-800 dark:bg-amber-900/40 dark:text-amber-300">
            <Lock aria-hidden="true" className="h-3 w-3" />
            Yes
          </span>
        ) : (
          <span className="text-xs text-neutral-500 dark:text-neutral-400">No</span>
        ),
    },
    {
      accessorKey: 'status',
      header: 'Status',
      cell: (info) => {
        const instance = info.row.original
        const meta = info.table.options.meta as InstanceTableMeta | undefined
        return <StatusBadge status={instance.status} latencyMs={meta?.latenciesById?.[instance.id]} />
      },
    },
    {
      id: 'actions',
      header: 'Actions',
      cell: (info) => {
        const instance = info.row.original
        return (
          <div className="flex flex-nowrap items-center gap-1.5 whitespace-nowrap">
            <button
              type="button"
              aria-label={`Browse keys for ${instance.name}`}
              onClick={() => onOpenKeys(instance)}
              className="inline-flex items-center gap-1 rounded border border-neutral-300 px-2 py-1 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
            >
              <KeyRound aria-hidden="true" className="h-3 w-3" />
              Keys
            </button>
            <button
              type="button"
              aria-label={`Open dashboard for ${instance.name}`}
              onClick={() => onOpenDashboard(instance)}
              className="inline-flex items-center gap-1 rounded border border-neutral-300 px-2 py-1 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
            >
              <LayoutDashboard aria-hidden="true" className="h-3 w-3" />
              Dashboard
            </button>
            {cliEnabled && (
              <button
                type="button"
                aria-label={`Open CLI for ${instance.name}`}
                onClick={() => onOpenCli(instance)}
                className="inline-flex items-center gap-1 rounded border border-neutral-300 px-2 py-1 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
              >
                <Terminal aria-hidden="true" className="h-3 w-3" />
                CLI
              </button>
            )}
            <TestConnectionButton instance={instance} onTestConnection={onTestConnection} />
          </div>
        )
      },
    },
  ]
}
