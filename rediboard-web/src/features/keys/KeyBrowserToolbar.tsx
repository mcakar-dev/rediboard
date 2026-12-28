import { type FormEvent, useState } from 'react'
import * as DropdownMenu from '@radix-ui/react-dropdown-menu'
import {
  BookmarkPlus,
  ChevronDown,
  Download,
  FolderTree,
  List,
  Plus,
  RefreshCw,
  Search,
  SlidersHorizontal,
  Trash2,
} from 'lucide-react'
import { DEFAULT_SCAN_PATTERN } from '@/api/keys'
import type { RedisDataType } from '@/api/types'
import { getRedisTypeBadgeClasses } from '@/lib/badgeStyles'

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

const ACTION_BUTTON_CLASS =
  'inline-flex items-center gap-1.5 rounded-md border border-neutral-300 bg-white px-2.5 py-1.5 text-xs font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-300 dark:hover:bg-neutral-800'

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
  const [showExclude, setShowExclude] = useState(Boolean(appliedExcludePattern))

  const handlePatternSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const normalizedPattern = patternInput.trim() || DEFAULT_SCAN_PATTERN
    const normalizedExclude = excludeInput.trim() || undefined
    setPatternInput(normalizedPattern)
    setExcludeInput(normalizedExclude ?? '')
    onApplyFilters(normalizedPattern, normalizedExclude)
  }

  return (
    <div className="space-y-2.5">
      <div className="flex flex-wrap items-center justify-between gap-2.5">
        <form onSubmit={handlePatternSubmit} className="flex flex-wrap items-center gap-2">
          <div className="relative">
            <Search
              aria-hidden="true"
              className="pointer-events-none absolute top-1/2 left-2.5 h-3.5 w-3.5 -translate-y-1/2 text-neutral-400"
            />
            <input
              type="text"
              aria-label="Key pattern filter"
              value={patternInput}
              onChange={(event) => setPatternInput(event.target.value)}
              placeholder="Filter by pattern (e.g. user:*)"
              className="w-56 rounded-md border border-neutral-300 bg-white py-1.5 pr-2.5 pl-8 font-mono text-xs text-neutral-900 dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-100"
            />
          </div>
          <button
            type="button"
            aria-expanded={showExclude}
            onClick={() => setShowExclude((prev) => !prev)}
            className={`${ACTION_BUTTON_CLASS} ${showExclude ? 'border-neutral-400 bg-neutral-100 dark:bg-neutral-800' : ''}`}
          >
            <SlidersHorizontal aria-hidden="true" className="h-3.5 w-3.5" />
            Exclude
          </button>
          {showExclude && (
            <input
              type="text"
              aria-label="Key exclude pattern filter"
              value={excludeInput}
              onChange={(event) => setExcludeInput(event.target.value)}
              placeholder="Exclude pattern (e.g. *:temp)"
              className="w-48 rounded-md border border-neutral-300 bg-white px-2.5 py-1.5 font-mono text-xs text-neutral-900 dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-100"
            />
          )}
          <button
            type="submit"
            className="rounded-md bg-neutral-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Filter
          </button>
          <button type="button" onClick={onRefresh} className={ACTION_BUTTON_CLASS}>
            <RefreshCw aria-hidden="true" className="h-3.5 w-3.5" />
            Refresh
          </button>
          <button type="button" onClick={onOpenSaveViewModal} className={ACTION_BUTTON_CLASS}>
            <BookmarkPlus aria-hidden="true" className="h-3.5 w-3.5" />
            Save View
          </button>
        </form>

        <div className="flex flex-wrap items-center gap-2">
          {visibleCount > 0 && (
            <DropdownMenu.Root>
              <DropdownMenu.Trigger asChild>
                <button type="button" aria-label="Export" className={ACTION_BUTTON_CLASS}>
                  <Download aria-hidden="true" className="h-3.5 w-3.5" />
                  Export
                  <ChevronDown aria-hidden="true" className="h-3 w-3 text-neutral-400" />
                </button>
              </DropdownMenu.Trigger>
              <DropdownMenu.Portal>
                <DropdownMenu.Content
                  align="end"
                  sideOffset={4}
                  className="z-[60] min-w-36 rounded-md border border-neutral-200 bg-white p-1 shadow-lg dark:border-neutral-700 dark:bg-neutral-900"
                >
                  <DropdownMenu.Item
                    onSelect={() => onExportKeys('json')}
                    className="cursor-pointer rounded px-2.5 py-1.5 text-xs font-medium text-neutral-700 outline-none hover:bg-neutral-100 focus:bg-neutral-100 dark:text-neutral-200 dark:hover:bg-neutral-800 dark:focus:bg-neutral-800"
                  >
                    Export JSON
                  </DropdownMenu.Item>
                  <DropdownMenu.Item
                    onSelect={() => onExportKeys('csv')}
                    className="cursor-pointer rounded px-2.5 py-1.5 text-xs font-medium text-neutral-700 outline-none hover:bg-neutral-100 focus:bg-neutral-100 dark:text-neutral-200 dark:hover:bg-neutral-800 dark:focus:bg-neutral-800"
                  >
                    Export CSV
                  </DropdownMenu.Item>
                </DropdownMenu.Content>
              </DropdownMenu.Portal>
            </DropdownMenu.Root>
          )}
          {!readOnly && selectedCount > 0 && (
            <button
              type="button"
              onClick={onRequestBulkDelete}
              className="inline-flex items-center gap-1.5 rounded-md bg-red-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-red-700"
            >
              <Trash2 aria-hidden="true" className="h-3.5 w-3.5" />
              {`Delete Selected (${selectedCount})`}
            </button>
          )}
          {!readOnly && (
            <button
              type="button"
              onClick={onOpenCreateModal}
              className="inline-flex items-center gap-1.5 rounded-md bg-red-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-red-700"
            >
              <Plus aria-hidden="true" className="h-3.5 w-3.5" />
              New Key
            </button>
          )}
          <div className="inline-flex overflow-hidden rounded-md border border-neutral-300 bg-white dark:border-neutral-700 dark:bg-neutral-900" role="group" aria-label="View mode">
            <button
              type="button"
              aria-pressed={viewMode === 'flat'}
              onClick={() => onChangeViewMode('flat')}
              className={`inline-flex items-center gap-1 px-2.5 py-1.5 text-xs font-medium ${viewMode === 'flat' ? 'bg-neutral-900 text-white dark:bg-neutral-100 dark:text-neutral-900' : 'text-neutral-700 hover:bg-neutral-100 dark:text-neutral-300 dark:hover:bg-neutral-800'}`}
            >
              <List aria-hidden="true" className="h-3.5 w-3.5" />
              Flat View
            </button>
            <button
              type="button"
              aria-pressed={viewMode === 'tree'}
              onClick={() => onChangeViewMode('tree')}
              className={`inline-flex items-center gap-1 px-2.5 py-1.5 text-xs font-medium ${viewMode === 'tree' ? 'bg-neutral-900 text-white dark:bg-neutral-100 dark:text-neutral-900' : 'text-neutral-700 hover:bg-neutral-100 dark:text-neutral-300 dark:hover:bg-neutral-800'}`}
            >
              <FolderTree aria-hidden="true" className="h-3.5 w-3.5" />
              Tree View
            </button>
          </div>
        </div>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Filter by data type">
          {DATA_TYPE_FILTERS.map((filter) => {
            const isSelected = selectedType === filter.value
            const activeClass = filter.value
              ? getRedisTypeBadgeClasses(filter.value)
              : 'bg-neutral-900 text-white dark:bg-neutral-100 dark:text-neutral-900'
            return (
              <button
                key={filter.label}
                type="button"
                aria-pressed={isSelected}
                onClick={() => onSelectType(filter.value)}
                className={`rounded-full px-2.5 py-0.5 text-xs font-medium uppercase transition-colors ${isSelected ? activeClass : 'bg-neutral-100 text-neutral-600 hover:bg-neutral-200 dark:bg-neutral-800 dark:text-neutral-300 dark:hover:bg-neutral-700'}`}
              >
                {filter.label}
              </button>
            )
          })}
        </div>
        <span className="font-mono text-xs text-neutral-500 dark:text-neutral-400">
          {`Showing ${visibleCount} keys (est. total: ${totalEstimate})`}
        </span>
      </div>
    </div>
  )
}
