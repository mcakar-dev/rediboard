import { Server } from 'lucide-react'
import { useSearchParams } from 'react-router-dom'
import { DEFAULT_SCAN_PATTERN } from '@/api/keys'
import type { RedisDataType } from '@/api/types'
import { EmptyState } from '@/components/common/EmptyState'
import { useResolvedInstanceRoute } from '@/hooks/useResolvedInstanceRoute'
import { KeyBrowserWorkspace } from './KeyBrowserWorkspace'

const VALID_REDIS_DATA_TYPES = new Set<RedisDataType>([
  'string',
  'hash',
  'list',
  'set',
  'zset',
  'stream',
])

function parseTypeSearchParam(rawType: string | null): RedisDataType | undefined {
  if (!rawType) {
    return undefined
  }
  const normalized = rawType.toLowerCase() as RedisDataType
  return VALID_REDIS_DATA_TYPES.has(normalized) ? normalized : undefined
}

export function KeyBrowser() {
  const { resolvedInstanceId, resolvedDatabase, isReadOnly } = useResolvedInstanceRoute()
  const [searchParams] = useSearchParams()

  if (!resolvedInstanceId) {
    return (
      <EmptyState
        icon={<Server className="h-5 w-5" />}
        title="Select an instance to browse keys."
        description="Choose a Redis instance from the switcher in the header to scan and manage keys."
      />
    )
  }

  const initialPattern = searchParams.get('pattern')?.trim() || DEFAULT_SCAN_PATTERN
  const initialExcludePattern = searchParams.get('excludePattern')?.trim() || undefined
  const initialType = parseTypeSearchParam(searchParams.get('type'))
  const presetKey = `${resolvedInstanceId}:${resolvedDatabase}:${initialPattern}:${initialExcludePattern ?? ''}:${initialType ?? ''}`

  return (
    <KeyBrowserWorkspace
      key={presetKey}
      instanceId={resolvedInstanceId}
      database={resolvedDatabase}
      isReadOnly={isReadOnly}
      initialPattern={initialPattern}
      initialExcludePattern={initialExcludePattern}
      initialType={initialType}
    />
  )
}
