import type { ConnectionStatus } from '@/api/types'

export interface StatusBadgeProps {
  status: ConnectionStatus
}

const STATUS_STYLES: Record<ConnectionStatus, string> = {
  CONNECTED: 'bg-green-100 text-green-800',
  DISCONNECTED: 'bg-gray-100 text-gray-800',
  ERROR: 'bg-red-100 text-red-800',
}

const DEFAULT_STATUS_STYLE = 'bg-gray-100 text-gray-800'

export function StatusBadge({ status }: StatusBadgeProps) {
  return (
    <span
      className={`inline-flex items-center rounded-full px-2 py-0.5 text-xs font-medium ${STATUS_STYLES[status] ?? DEFAULT_STATUS_STYLE}`}
    >
      {status}
    </span>
  )
}
