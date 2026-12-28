import type { ConnectionStatus } from '@/api/types'
import { getStatusDotClass } from '@/lib/badgeStyles'

export interface StatusBadgeProps {
  status: ConnectionStatus
  latencyMs?: number
}

const STATUS_STYLES: Record<ConnectionStatus, string> = {
  CONNECTED:
    'bg-emerald-50 text-emerald-700 ring-1 ring-inset ring-emerald-600/20 dark:bg-emerald-950/50 dark:text-emerald-300 dark:ring-emerald-400/20',
  DISCONNECTED:
    'bg-neutral-100 text-neutral-700 ring-1 ring-inset ring-neutral-500/20 dark:bg-neutral-800 dark:text-neutral-300 dark:ring-neutral-400/20',
  ERROR:
    'bg-red-50 text-red-700 ring-1 ring-inset ring-red-600/20 dark:bg-red-950/50 dark:text-red-300 dark:ring-red-400/20',
}

const DEFAULT_STATUS_STYLE =
  'bg-neutral-100 text-neutral-700 ring-1 ring-inset ring-neutral-500/20 dark:bg-neutral-800 dark:text-neutral-300 dark:ring-neutral-400/20'

export function StatusBadge({ status, latencyMs }: StatusBadgeProps) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 whitespace-nowrap rounded-full px-2.5 py-0.5 text-[11px] font-medium ${STATUS_STYLES[status] ?? DEFAULT_STATUS_STYLE}`}
    >
      <span
        aria-hidden="true"
        className={`h-1.5 w-1.5 shrink-0 rounded-full ${getStatusDotClass(status)}`}
      />
      <span>{status}</span>
      {latencyMs !== undefined && (
        <span className="font-mono text-[10px] opacity-80">{`· ${latencyMs}ms`}</span>
      )}
    </span>
  )
}
