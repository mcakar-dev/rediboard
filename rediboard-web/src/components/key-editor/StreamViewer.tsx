import { Fragment, type FormEvent, useState } from 'react'
import { DEFAULT_STREAM_END, DEFAULT_STREAM_START } from '@/api/keys'
import type { StreamEntry } from '@/api/types'
import { formatBytes } from '@/features/keys/namespaceTree'
import { useUiStore } from '@/stores/uiStore'
import { ValueInspector } from './ValueInspector'

export interface StreamViewerProps {
  entries: StreamEntry[]
  length: number
  memoryUsageBytes: number
  hasMore: boolean
  isLoading: boolean
  isFetchingNextPage: boolean
  isMutating: boolean
  readOnly: boolean
  onApplyRange: (start: string, end: string) => void
  onAddEntry: (id: string, fields: Record<string, string>) => void
  onDeleteEntry: (id: string) => void
  onLoadMore: () => void
}

const MAX_JS_DATE_MILLIS = 8_640_000_000_000_000

function decodeStreamTimestamp(entryId: string): string {
  const dashIndex = entryId.indexOf('-')
  const prefix = dashIndex >= 0 ? entryId.slice(0, dashIndex) : entryId
  const millis = Number(prefix)
  if (!/^\d+$/.test(prefix) || millis <= 0 || millis > MAX_JS_DATE_MILLIS) {
    return '—'
  }
  return new Date(millis).toISOString()
}

export function StreamViewer({
  entries,
  length,
  memoryUsageBytes,
  hasMore,
  isLoading,
  isFetchingNextPage,
  isMutating,
  readOnly,
  onApplyRange,
  onAddEntry,
  onDeleteEntry,
  onLoadMore,
}: StreamViewerProps) {
  const [startInput, setStartInput] = useState(DEFAULT_STREAM_START)
  const [endInput, setEndInput] = useState(DEFAULT_STREAM_END)
  const [entryIdInput, setEntryIdInput] = useState('*')
  const [fieldNameInput, setFieldNameInput] = useState('')
  const [fieldValueInput, setFieldValueInput] = useState('')
  const [expandedIds, setExpandedIds] = useState<Set<string>>(() => new Set())
  const addToast = useUiStore((state) => state.addToast)

  const handleRangeSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    onApplyRange(
      startInput.trim() || DEFAULT_STREAM_START,
      endInput.trim() || DEFAULT_STREAM_END,
    )
  }

  const handleAddSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const trimmedField = fieldNameInput.trim()
    if (!trimmedField) {
      return
    }
    const resolvedId = entryIdInput.trim() || '*'
    onAddEntry(resolvedId, { [trimmedField]: fieldValueInput })
    setEntryIdInput('*')
    setFieldNameInput('')
    setFieldValueInput('')
  }

  const toggleExpanded = (id: string) => {
    setExpandedIds((prev) => {
      const next = new Set(prev)
      if (next.has(id)) {
        next.delete(id)
      } else {
        next.add(id)
      }
      return next
    })
  }

  const handleCopyEntry = async (entry: StreamEntry) => {
    try {
      await navigator.clipboard.writeText(JSON.stringify(entry, null, 2))
      addToast(`Copied stream entry ${entry.id} to clipboard`, 'info')
    } catch {
      addToast('Failed to copy stream entry to clipboard', 'error')
    }
  }

  return (
    <div className="flex min-h-0 flex-1 flex-col gap-3 text-xs">
      <div className="flex shrink-0 flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-neutral-600 dark:text-neutral-400">
          <span>{`Entries: ${length}`}</span>
          <span>•</span>
          <span>{`Loaded: ${entries.length}`}</span>
          <span>•</span>
          <span>{`Memory: ${formatBytes(memoryUsageBytes)}`}</span>
        </div>
        <form onSubmit={handleRangeSubmit} className="flex items-center gap-1.5">
          <input
            type="text"
            aria-label="Stream range start ID"
            value={startInput}
            onChange={(event) => setStartInput(event.target.value)}
            placeholder="Start (-)"
            className="w-28 rounded border border-neutral-300 bg-white px-2 py-1 font-mono dark:border-neutral-700 dark:bg-neutral-900"
          />
          <input
            type="text"
            aria-label="Stream range end ID"
            value={endInput}
            onChange={(event) => setEndInput(event.target.value)}
            placeholder="End (+)"
            className="w-28 rounded border border-neutral-300 bg-white px-2 py-1 font-mono dark:border-neutral-700 dark:bg-neutral-900"
          />
          <button
            type="submit"
            className="rounded border border-neutral-300 px-2.5 py-1 font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Apply Range
          </button>
        </form>
      </div>

      {!readOnly && (
        <form
          onSubmit={handleAddSubmit}
          aria-label="Add stream entry form"
          className="grid shrink-0 grid-cols-1 gap-2 rounded border border-neutral-200 bg-neutral-50 p-2.5 sm:grid-cols-6 dark:border-neutral-800 dark:bg-neutral-950/40"
        >
          <input
            type="text"
            aria-label="Stream entry ID"
            value={entryIdInput}
            onChange={(event) => setEntryIdInput(event.target.value)}
            placeholder="ID (*)"
            className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono dark:border-neutral-700 dark:bg-neutral-900"
          />
          <input
            type="text"
            aria-label="Stream field name"
            value={fieldNameInput}
            onChange={(event) => setFieldNameInput(event.target.value)}
            placeholder="Field name"
            className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono sm:col-span-2 dark:border-neutral-700 dark:bg-neutral-900"
          />
          <input
            type="text"
            aria-label="Stream field value"
            value={fieldValueInput}
            onChange={(event) => setFieldValueInput(event.target.value)}
            placeholder="Field value"
            className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono sm:col-span-2 dark:border-neutral-700 dark:bg-neutral-900"
          />
          <button
            type="submit"
            disabled={!fieldNameInput.trim() || isMutating}
            className="rounded bg-neutral-900 px-2.5 py-1 font-medium text-white hover:bg-neutral-800 disabled:cursor-not-allowed disabled:opacity-50 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Add Entry
          </button>
        </form>
      )}

      {isLoading ? (
        <p>Loading stream entries…</p>
      ) : entries.length === 0 ? (
        <p className="text-neutral-500 dark:text-neutral-400">
          No stream entries in the selected range.
        </p>
      ) : (
        <div className="min-h-0 flex-1 overflow-x-auto overflow-y-auto rounded border border-neutral-200 dark:border-neutral-800">
          <table className="w-full text-left">
            <thead className="sticky top-0 z-10 border-b bg-neutral-50 text-neutral-600 dark:border-neutral-800 dark:bg-neutral-950 dark:text-neutral-400">
              <tr>
                <th className="px-2.5 py-1.5 font-medium">Entry ID</th>
                <th className="px-2.5 py-1.5 font-medium">Timestamp</th>
                <th className="px-2.5 py-1.5 font-medium">Fields</th>
                <th className="px-2.5 py-1.5 text-right font-medium">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-neutral-200 dark:divide-neutral-800">
              {entries.map((entry) => {
                const isExpanded = expandedIds.has(entry.id)
                return (
                  <Fragment key={entry.id}>
                    <tr>
                      <td className="whitespace-nowrap px-2.5 py-1.5 font-mono font-medium">
                        {entry.id}
                      </td>
                      <td className="whitespace-nowrap px-2.5 py-1.5 font-mono text-neutral-500 dark:text-neutral-400">
                        {decodeStreamTimestamp(entry.id)}
                      </td>
                      <td className="break-all px-2.5 py-1.5 font-mono">
                        {JSON.stringify(entry.fields)}
                      </td>
                      <td className="whitespace-nowrap px-2.5 py-1.5 text-right">
                        <div className="inline-flex items-center gap-1">
                          <button
                            type="button"
                            aria-label={`${isExpanded ? 'Collapse' : 'Expand'} entry ${entry.id}`}
                            onClick={() => toggleExpanded(entry.id)}
                            className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                          >
                            {isExpanded ? 'Hide' : 'Inspect'}
                          </button>
                          <button
                            type="button"
                            aria-label={`Copy entry ${entry.id}`}
                            onClick={() => void handleCopyEntry(entry)}
                            className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                          >
                            Copy
                          </button>
                          {!readOnly && (
                            <button
                              type="button"
                              disabled={isMutating}
                              aria-label={`Delete entry ${entry.id}`}
                              onClick={() => onDeleteEntry(entry.id)}
                              className="rounded bg-red-600 px-2 py-0.5 text-white hover:bg-red-700 disabled:opacity-50"
                            >
                              Delete
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                    {isExpanded && (
                      <tr className="bg-neutral-50/70 dark:bg-neutral-950/50">
                        <td colSpan={4} className="space-y-2 px-3 py-2">
                          <dl className="grid grid-cols-1 gap-1 sm:grid-cols-2">
                            {Object.entries(entry.fields).map(([fieldKey, fieldVal]) => (
                              <div
                                key={fieldKey}
                                className="flex items-baseline gap-2 font-mono text-xs"
                              >
                                <dt className="font-semibold text-neutral-700 dark:text-neutral-300">
                                  {`${fieldKey}:`}
                                </dt>
                                <dd className="break-all text-neutral-900 dark:text-neutral-100">
                                  {fieldVal}
                                </dd>
                              </div>
                            ))}
                          </dl>
                          <ValueInspector
                            label={entry.id}
                            value={JSON.stringify(entry.fields)}
                          />
                        </td>
                      </tr>
                    )}
                  </Fragment>
                )
              })}
            </tbody>
          </table>
        </div>
      )}

      {hasMore && (
        <div className="flex shrink-0 justify-center pt-1">
          <button
            type="button"
            disabled={isFetchingNextPage}
            onClick={onLoadMore}
            className="rounded border border-neutral-300 px-3 py-1 font-medium text-neutral-700 hover:bg-neutral-50 disabled:opacity-60 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            {isFetchingNextPage ? 'Loading more entries…' : 'Load More Entries'}
          </button>
        </div>
      )}
    </div>
  )
}
