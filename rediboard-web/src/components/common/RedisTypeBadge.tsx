import { getRedisTypeBadgeClasses } from '@/lib/badgeStyles'

export interface RedisTypeBadgeProps {
  type: string
  className?: string
}

export function RedisTypeBadge({ type, className = '' }: RedisTypeBadgeProps) {
  return (
    <span
      className={`inline-flex items-center rounded px-2 py-0.5 font-mono text-[11px] font-semibold uppercase tracking-wide ${getRedisTypeBadgeClasses(type)} ${className}`.trim()}
    >
      {type}
    </span>
  )
}
