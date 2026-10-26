import { type FormEvent, useState } from 'react'
import { DEFAULT_SCAN_PATTERN } from '@/api/keys'
import { formatBytes } from '@/features/keys/namespaceTree'
import type { HashFieldEntry } from '@/hooks/useCollectionKey'
import { useUiStore } from '@/stores/uiStore'

export interface HashEditorProps {
  entries: HashFieldEntry[]
  fieldCount: number
  memoryUsageBytes: number
  hasMore: boolean
  isLoading: boolean
  isFetchingNextPage: boolean
  isMutating: boolean
  readOnly: boolean
  onApplyPattern: (pattern: string) => void
  onUpsertField: (field: string, value: string) => void
  onDeleteField: (field: string) => void
  onLoadMore: () => void
}

export function HashEditor({
  entries,
  fieldCount,
  memoryUsageBytes,
  hasMore,
  isLoading,
  isFetchingNextPage,
  isMutating,
  readOnly,
  onApplyPattern,
  onUpsertField,
  onDeleteField,
  onLoadMore,
}: HashEditorProps) {
  const [patternInput, setPatternInput] = useState(DEFAULT_SCAN_PATTERN)
  const [fieldInput, setFieldInput] = useState('')
  const [valueInput, setValueInput] = useState('')
  const addToast = useUiStore((state) => state.addToast)

  const handleFilterSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    onApplyPattern(patternInput.trim() || DEFAULT_SCAN_PATTERN)
  }

  const handleUpsertSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const trimmedField = fieldInput.trim()
    if (!trimmedField) {
      return
    }
    onUpsertField(trimmedField, valueInput)
    setFieldInput('')
    setValueInput('')
  }

  const handleCopyValue = async (fieldValue: string) => {
    try {
      await navigator.clipboard.writeText(fieldValue)
      addToast('Copied field value to clipboard', 'info')
    } catch {
      addToast('Failed to copy value to clipboard', 'error')
    }
  }

  return (
    <div className="space-y-3 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-neutral-600 dark:text-neutral-400">
          <span>{`Fields: ${fieldCount}`}</span>
          <span>•</span>
          <span>{`Memory: ${formatBytes(memoryUsageBytes)}`}</span>
        </div>
        <form onSubmit={handleFilterSubmit} className="flex items-center gap-1.5">
          <input
            type="text"
            aria-label="Filter hash fields"
            value={patternInput}
            onChange={(event) => setPatternInput(event.target.value)}
            placeholder="Field pattern (*)"
            className="w-36 rounded border border-neutral-300 bg-white px-2 py-1 font-mono dark:border-neutral-700 dark:bg-neutral-900"
          />
          <button
            type="submit"
            className="rounded border border-neutral-300 px-2.5 py-1 font-medium text-neutral-700 hover:bg-neutral-50 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            Filter
          </button>
        </form>
      </div>

      {!readOnly && (
        <form
          onSubmit={handleUpsertSubmit}
          aria-label="Upsert hash field form"
          className="grid grid-cols-1 gap-2 rounded border border-neutral-200 bg-neutral-50 p-2.5 sm:grid-cols-5 dark:border-neutral-800 dark:bg-neutral-950/40"
        >
          <input
            type="text"
            aria-label="Hash field name"
            value={fieldInput}
            onChange={(event) => setFieldInput(event.target.value)}
            placeholder="Field name"
            className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono sm:col-span-2 dark:border-neutral-700 dark:bg-neutral-900"
          />
          <input
            type="text"
            aria-label="Hash field value"
            value={valueInput}
            onChange={(event) => setValueInput(event.target.value)}
            placeholder="Field value"
            className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono sm:col-span-2 dark:border-neutral-700 dark:bg-neutral-900"
          />
          <button
            type="submit"
            disabled={!fieldInput.trim() || isMutating}
            className="rounded bg-neutral-900 px-2.5 py-1 font-medium text-white hover:bg-neutral-800 disabled:cursor-not-allowed disabled:opacity-50 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Save Field
          </button>
        </form>
      )}

      {isLoading ? (
        <p>Loading hash fields…</p>
      ) : entries.length === 0 ? (
        <p className="text-neutral-500 dark:text-neutral-400">No hash fields match the filter.</p>
      ) : (
        <div className="overflow-x-auto rounded border border-neutral-200 dark:border-neutral-800">
          <table className="w-full text-left">
            <thead className="border-b bg-neutral-50 text-neutral-600 dark:border-neutral-800 dark:bg-neutral-950 dark:text-neutral-400">
              <tr>
                <th className="px-2.5 py-1.5 font-medium">Field</th>
                <th className="px-2.5 py-1.5 font-medium">Value</th>
                <th className="px-2.5 py-1.5 text-right font-medium">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-neutral-200 dark:divide-neutral-800">
              {entries.map((entry) => (
                <tr key={entry.field}>
                  <td className="break-all px-2.5 py-1.5 font-mono font-medium">{entry.field}</td>
                  <td className="break-all px-2.5 py-1.5 font-mono">{entry.value}</td>
                  <td className="whitespace-nowrap px-2.5 py-1.5 text-right">
                    <div className="inline-flex items-center gap-1">
                      <button
                        type="button"
                        aria-label={`Copy field ${entry.field}`}
                        onClick={() => void handleCopyValue(entry.value)}
                        className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                      >
                        Copy
                      </button>
                      {!readOnly && (
                        <>
                          <button
                            type="button"
                            aria-label={`Edit field ${entry.field}`}
                            onClick={() => {
                              setFieldInput(entry.field)
                              setValueInput(entry.value)
                            }}
                            className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            disabled={isMutating}
                            aria-label={`Delete field ${entry.field}`}
                            onClick={() => onDeleteField(entry.field)}
                            className="rounded bg-red-600 px-2 py-0.5 text-white hover:bg-red-700 disabled:opacity-50"
                          >
                            Delete
                          </button>
                        </>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {hasMore && (
        <div className="flex justify-center pt-1">
          <button
            type="button"
            disabled={isFetchingNextPage}
            onClick={onLoadMore}
            className="rounded border border-neutral-300 px-3 py-1 font-medium text-neutral-700 hover:bg-neutral-50 disabled:opacity-60 dark:border-neutral-700 dark:text-neutral-300 dark:hover:bg-neutral-800"
          >
            {isFetchingNextPage ? 'Loading more fields…' : 'Load More Fields'}
          </button>
        </div>
      )}
    </div>
  )
}
