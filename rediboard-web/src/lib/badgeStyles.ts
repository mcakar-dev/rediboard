import type { ConnectionStatus } from '@/api/types'

export const STATUS_DOT_STYLES: Record<ConnectionStatus, string> = {
  CONNECTED: 'bg-emerald-500',
  DISCONNECTED: 'bg-neutral-400',
  ERROR: 'bg-red-500',
}

const DEFAULT_DOT_STYLE = 'bg-neutral-400'

export function getStatusDotClass(status: ConnectionStatus): string {
  return STATUS_DOT_STYLES[status] ?? DEFAULT_DOT_STYLE
}

export const REDIS_TYPE_BADGE_STYLES: Record<string, string> = {
  string:
    'bg-emerald-50 text-emerald-700 ring-1 ring-inset ring-emerald-600/20 dark:bg-emerald-950/50 dark:text-emerald-300 dark:ring-emerald-400/20',
  hash: 'bg-blue-50 text-blue-700 ring-1 ring-inset ring-blue-600/20 dark:bg-blue-950/50 dark:text-blue-300 dark:ring-blue-400/20',
  list: 'bg-amber-50 text-amber-700 ring-1 ring-inset ring-amber-600/20 dark:bg-amber-950/50 dark:text-amber-300 dark:ring-amber-400/20',
  set: 'bg-violet-50 text-violet-700 ring-1 ring-inset ring-violet-600/20 dark:bg-violet-950/50 dark:text-violet-300 dark:ring-violet-400/20',
  zset: 'bg-rose-50 text-rose-700 ring-1 ring-inset ring-rose-600/20 dark:bg-rose-950/50 dark:text-rose-300 dark:ring-rose-400/20',
  stream:
    'bg-cyan-50 text-cyan-700 ring-1 ring-inset ring-cyan-600/20 dark:bg-cyan-950/50 dark:text-cyan-300 dark:ring-cyan-400/20',
}

const DEFAULT_TYPE_BADGE_STYLE =
  'bg-neutral-100 text-neutral-700 ring-1 ring-inset ring-neutral-500/20 dark:bg-neutral-800 dark:text-neutral-300 dark:ring-neutral-400/20'

export function getRedisTypeBadgeClasses(type: string): string {
  return REDIS_TYPE_BADGE_STYLES[type.toLowerCase()] ?? DEFAULT_TYPE_BADGE_STYLE
}
