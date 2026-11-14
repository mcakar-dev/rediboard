import { type FormEvent, useState } from 'react'
import { DEFAULT_SCAN_PATTERN } from '@/api/keys'
import type { RedisDataType } from '@/api/types'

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
export type KeyExportFormat = 'json' | 'csv'

export interface KeyBrowserToolbarProps {
  readOnly: boolean
  selectedCount: number
  visibleCount: number
  totalEstimate: number
  appliedPattern: string
  appliedExcludePattern?: string
  selectedType: RedisDataType | undefined
  viewMode: KeyViewMode
  onApplyFilters: (pattern: string, excludePattern?: string) => void
  onRefresh: () => void
  onSelectType: (type: RedisDataType | undefined) => void
  onChangeViewMode: (mode: KeyViewMode) => void
  onOpenCreateModal: () => void
  onOpenSaveViewModal: () => void
  onExportKeys: (format: KeyExportFormat) => void
  onRequestBulkDelete: () => void
}

export function KeyBrowserToolbar({
  readOnly,
  selectedCount,
  visibleCount,
  totalEstimate,
  appliedPattern,
  appliedExcludePattern,
  selectedType,
  viewMode,
  onApplyFilters,
  onRefresh,
  onSelectType,
  onChangeViewMode,
  onOpenCreateModal,
  onOpenSaveViewModal,
  onExportKeys,
  onRequestBulkDelete,
}: KeyBrowserToolbarProps) {
  const [patternInput, setPatternInput] = useState(appliedPattern)
  const [excludeInput, setExcludeInput] = useState(appliedExcludePattern ?? '')

  const handlePatternSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const normalizedPattern = patternInput.trim() || DEFAULT_SCAN_PATTERN
    const normalizedExclude = excludeInput.trim() || undefined
    setPatternInput(normalizedPattern)
    setExcludeInput(normalizedExclude ?? '')
    onApplyFilters(normalizedPattern, normalizedExclude)
  }

  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <form onSubmit={handlePatternSubmit} className="flex flex-wrap items-center gap-2">
          <input
            type="text"
            aria-label="Key pattern filter"
            value={patternInput}
            onChange={(event) => setPatternInput(event.target.value)}
            placeholder="Filter by pattern (e.g. user:*)"
            className="w-56 rounded border border-neutral-300 bg-white px-3 py-1.5 font-mono text-xs text-neutral-900 dark:border-neutral-700 dark:bg-neutral-800 dark:text-neutral-100"
          />
          <input
            type="text"
            aria-label="Key exclude pattern filter"
            value={excludeInput}
            onChange={(event) => setExcludeInput(event.target.value)}
            placeholder="Exclude pattern (e.g. *:temp)"
            className="w-48 rounded border border-neutral-300 bg-white px-3 py-1.5 font-mono text-xs text-neutral-900 dark:border-neutral-700 dark:bg-neutral-800 dark:text-neutral-100"
          />
          <button
            type="submit"
            className="rounded bg-neutral-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Filter
          </button>
          <button
            type="button"
            onClick={onRefresh}
            className="rounded border border-neutral-300 px-3 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Refresh
          </button>
          <button
            type="button"
            onClick={onOpenSaveViewModal}
            className="rounded border border-neutral-300 px-3 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Save View
          </button>
        </form>

        <div className="flex flex-wrap items-center gap-2">
          {visibleCount > 0 && (
            <>
              <button
                type="button"
                onClick={() => onExportKeys('json')}
                className="rounded border border-neutral-300 px-2.5 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
              >
                Export JSON
              </button>
              <button
                type="button"
                onClick={() => onExportKeys('csv')}
                className="rounded border border-neutral-300 px-2.5 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
              >
                Export CSV
              </button>
            </>
          )}
          {!readOnly && selectedCount > 0 && (
            <button
              type="button"
              onClick={onRequestBulkDelete}
              className="rounded bg-red-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-red-700"
            >
              {`Delete Selected (${selectedCount})`}
            </button>
          )}
          {!readOnly && (
            <button
              type="button"
              onClick={onOpenCreateModal}
              className="rounded bg-neutral-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
            >
              New Key
            </button>
          )}
          <span className="text-xs text-neutral-500 dark:text-neutral-400">
            {`Showing ${visibleCount} keys (est. total: ${totalEstimate})`}
          </span>
          <div
            className="inline-flex rounded border border-neutral-300 dark:border-neutral-700"
            role="group"
            aria-label="View mode"
          >
            <button
              type="button"
              aria-pressed={viewMode === 'flat'}
              onClick={() => onChangeViewMode('flat')}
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
              onClick={() => onChangeViewMode('tree')}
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
              onClick={() => onSelectType(filter.value)}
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
    </>
  )
}
