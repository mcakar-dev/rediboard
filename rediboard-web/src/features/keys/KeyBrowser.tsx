import { type FormEvent, useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import { DEFAULT_SCAN_PATTERN } from '@/api/keys'
import type { RedisDataType } from '@/api/types'
import { DataTable } from '@/components/data-table/DataTable'
import { useKeyScan } from '@/hooks/useKeyScan'
import { isValidDatabaseIndex, useInstanceStore } from '@/stores/instanceStore'
import { KeyTreeView } from './KeyTreeView'
import { keyColumns } from './keyColumns'

const DATA_TYPE_FILTERS: { label: string; value?: RedisDataType }[] = [
  { label: 'All' },
  { label: 'string', value: 'string' },
  { label: 'hash', value: 'hash' },
  { label: 'list', value: 'list' },
  { label: 'set', value: 'set' },
  { label: 'zset', value: 'zset' },
  { label: 'stream', value: 'stream' },
]

export type KeyViewMode = 'flat' | 'tree'

export function KeyBrowser() {
  const { instanceId: routeInstanceId, db: routeDb } = useParams<{
    instanceId?: string
    db?: string
  }>()
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)
  const setActiveInstanceId = useInstanceStore((state) => state.setActiveInstanceId)
  const setActiveDatabase = useInstanceStore((state) => state.setActiveDatabase)

  const parsedRouteDb = routeDb !== undefined ? Number(routeDb) : Number.NaN
  const hasValidRouteDb = isValidDatabaseIndex(parsedRouteDb)

  useEffect(() => {
    if (routeInstanceId && routeInstanceId !== activeInstanceId) {
      setActiveInstanceId(routeInstanceId)
    }
    if (hasValidRouteDb && parsedRouteDb !== activeDatabase) {
      setActiveDatabase(parsedRouteDb)
    }
  }, [
    routeInstanceId,
    hasValidRouteDb,
    parsedRouteDb,
    activeInstanceId,
    activeDatabase,
    setActiveInstanceId,
    setActiveDatabase,
  ])

  const resolvedInstanceId = routeInstanceId ?? activeInstanceId
  const resolvedDatabase = hasValidRouteDb ? parsedRouteDb : activeDatabase

  const [patternInput, setPatternInput] = useState(DEFAULT_SCAN_PATTERN)
  const [appliedPattern, setAppliedPattern] = useState(DEFAULT_SCAN_PATTERN)
  const [selectedType, setSelectedType] = useState<RedisDataType | undefined>(undefined)
  const [viewMode, setViewMode] = useState<KeyViewMode>('flat')

  const {
    keys,
    totalEstimate,
    hasMore,
    isLoading,
    isFetchingNextPage,
    isError,
    loadMore,
    refetch,
  } = useKeyScan({
    instanceId: resolvedInstanceId,
    database: resolvedDatabase,
    pattern: appliedPattern,
    type: selectedType,
  })

  if (!resolvedInstanceId) {
    return <p>Select an instance to browse keys.</p>
  }

  const handlePatternSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setAppliedPattern(patternInput.trim() || DEFAULT_SCAN_PATTERN)
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <form onSubmit={handlePatternSubmit} className="flex items-center gap-2">
          <input
            type="text"
            aria-label="Key pattern filter"
            value={patternInput}
            onChange={(event) => setPatternInput(event.target.value)}
            placeholder="Filter by pattern (e.g. user:*)"
            className="w-64 rounded border border-neutral-300 bg-white px-3 py-1.5 font-mono text-xs text-neutral-900 dark:border-neutral-700 dark:bg-neutral-800 dark:text-neutral-100"
          />
          <button
            type="submit"
            className="rounded bg-neutral-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Filter
          </button>
          <button
            type="button"
            onClick={() => refetch()}
            className="rounded border border-neutral-300 px-3 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Refresh
          </button>
        </form>

        <div className="flex items-center gap-2">
          <span className="text-xs text-neutral-500 dark:text-neutral-400">
            {`Showing ${keys.length} keys (est. total: ${totalEstimate})`}
          </span>
          <div className="inline-flex rounded border border-neutral-300 dark:border-neutral-700" role="group" aria-label="View mode">
            <button
              type="button"
              aria-pressed={viewMode === 'flat'}
              onClick={() => setViewMode('flat')}
              className={`px-2.5 py-1 text-xs font-medium ${
                viewMode === 'flat'
                  ? 'bg-neutral-900 text-white dark:bg-neutral-100 dark:text-neutral-900'
                  : 'text-neutral-700 hover:bg-neutral-100 dark:text-neutral-300 dark:hover:bg-neutral-800'
              }`}
            >
              Flat View
            </button>
            <button
              type="button"
              aria-pressed={viewMode === 'tree'}
              onClick={() => setViewMode('tree')}
              className={`px-2.5 py-1 text-xs font-medium ${
                viewMode === 'tree'
                  ? 'bg-neutral-900 text-white dark:bg-neutral-100 dark:text-neutral-900'
                  : 'text-neutral-700 hover:bg-neutral-100 dark:text-neutral-300 dark:hover:bg-neutral-800'
              }`}
            >
              Tree View
            </button>
          </div>
        </div>
      </div>

      <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Filter by data type">
        {DATA_TYPE_FILTERS.map((filter) => {
          const isSelected = selectedType === filter.value
          return (
            <button
              key={filter.label}
              type="button"
              aria-pressed={isSelected}
              onClick={() => setSelectedType(filter.value)}
              className={`rounded-full px-2.5 py-1 text-xs font-medium ${
                isSelected
                  ? 'bg-neutral-900 text-white dark:bg-neutral-100 dark:text-neutral-900'
                  : 'bg-neutral-100 text-neutral-700 hover:bg-neutral-200 dark:bg-neutral-800 dark:text-neutral-300 dark:hover:bg-neutral-700'
              }`}
            >
              {filter.label}
            </button>
          )
        })}
      </div>

      {isLoading && <p>Scanning keys…</p>}

      {isError && (
        <div role="alert" className="space-y-3">
          <p>Failed to scan keys.</p>
          <button
            type="button"
            onClick={() => refetch()}
            className="rounded bg-neutral-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Retry
          </button>
        </div>
      )}

      {!isLoading && !isError && keys.length === 0 && (
        <p>No keys found matching the current filter.</p>
      )}

      {!isLoading && !isError && keys.length > 0 && (
        <>
          {viewMode === 'flat' ? (
            <DataTable columns={keyColumns} data={keys} />
          ) : (
            <KeyTreeView keys={keys} />
          )}
          {hasMore && (
            <div className="flex justify-center pt-2">
              <button
                type="button"
                disabled={isFetchingNextPage}
                onClick={() => loadMore()}
                className="rounded border border-neutral-300 px-4 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 disabled:cursor-not-allowed disabled:opacity-60 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
              >
                {isFetchingNextPage ? 'Loading more…' : 'Load More'}
              </button>
            </div>
          )}
        </>
      )}
    </div>
  )
}
