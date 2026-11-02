import { Fragment, type FormEvent, useState } from 'react'
import type { ListPushPosition } from '@/api/types'
import { formatBytes } from '@/features/keys/namespaceTree'
import type { ListElementEntry } from '@/hooks/useOrderedKey'
import { useUiStore } from '@/stores/uiStore'
import { ValueInspector } from './ValueInspector'

export interface ListEditorProps {
  elements: ListElementEntry[]
  length: number
  memoryUsageBytes: number
  hasMore: boolean
  isLoading: boolean
  isFetchingNextPage: boolean
  isMutating: boolean
  readOnly: boolean
  onPushElement: (position: ListPushPosition, value: string) => void
  onUpdateElement: (index: number, value: string) => void
  onRemoveElement: (value: string) => void
  onLoadMore: () => void
}

export function ListEditor({
  elements,
  length,
  memoryUsageBytes,
  hasMore,
  isLoading,
  isFetchingNextPage,
  isMutating,
  readOnly,
  onPushElement,
  onUpdateElement,
  onRemoveElement,
  onLoadMore,
}: ListEditorProps) {
  const [pushPosition, setPushPosition] = useState<ListPushPosition>('TAIL')
  const [pushValueInput, setPushValueInput] = useState('')
  const [editingIndex, setEditingIndex] = useState<number | null>(null)
  const [editingValue, setEditingValue] = useState('')
  const [expandedIndices, setExpandedIndices] = useState<Set<number>>(() => new Set())
  const addToast = useUiStore((state) => state.addToast)

  const handlePushSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!pushValueInput.trim()) {
      return
    }
    onPushElement(pushPosition, pushValueInput)
    setPushValueInput('')
  }

  const handleSaveEdit = (index: number) => {
    onUpdateElement(index, editingValue)
    setEditingIndex(null)
    setEditingValue('')
  }

  const toggleExpanded = (index: number) => {
    setExpandedIndices((prev) => {
      const next = new Set(prev)
      if (next.has(index)) {
        next.delete(index)
      } else {
        next.add(index)
      }
      return next
    })
  }

  const handleCopyValue = async (elementValue: string) => {
    try {
      await navigator.clipboard.writeText(elementValue)
      addToast('Copied list element to clipboard', 'info')
    } catch {
      addToast('Failed to copy element to clipboard', 'error')
    }
  }

  return (
    <div className="flex min-h-0 flex-1 flex-col gap-3 text-xs">
      <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 text-neutral-600 dark:text-neutral-400">
        <div className="flex items-center gap-2">
          <span>{`Length: ${length}`}</span>
          <span>•</span>
          <span>{`Memory: ${formatBytes(memoryUsageBytes)}`}</span>
        </div>
        <span>{`Loaded: ${elements.length} of ${length}`}</span>
      </div>

      {!readOnly && (
        <form
          onSubmit={handlePushSubmit}
          aria-label="Push list element form"
          className="grid shrink-0 grid-cols-1 gap-2 rounded border border-neutral-200 bg-neutral-50 p-2.5 sm:grid-cols-5 dark:border-neutral-800 dark:bg-neutral-950/40"
        >
          <select
            aria-label="List push position"
            value={pushPosition}
            onChange={(event) => setPushPosition(event.target.value as ListPushPosition)}
            className="rounded border border-neutral-300 bg-white px-2 py-1 font-medium dark:border-neutral-700 dark:bg-neutral-900"
          >
            <option value="TAIL">TAIL (RPUSH)</option>
            <option value="HEAD">HEAD (LPUSH)</option>
          </select>
          <input
            type="text"
            aria-label="New list element value"
            value={pushValueInput}
            onChange={(event) => setPushValueInput(event.target.value)}
            placeholder="Element value"
            className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono sm:col-span-3 dark:border-neutral-700 dark:bg-neutral-900"
          />
          <button
            type="submit"
            disabled={!pushValueInput.trim() || isMutating}
            className="rounded bg-neutral-900 px-2.5 py-1 font-medium text-white hover:bg-neutral-800 disabled:cursor-not-allowed disabled:opacity-50 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Push Element
          </button>
        </form>
      )}

      {isLoading ? (
        <p>Loading list elements…</p>
      ) : elements.length === 0 ? (
        <p className="text-neutral-500 dark:text-neutral-400">No elements in this list.</p>
      ) : (
        <div className="min-h-0 flex-1 overflow-x-auto overflow-y-auto rounded border border-neutral-200 dark:border-neutral-800">
          <table className="w-full text-left">
            <thead className="sticky top-0 z-10 border-b bg-neutral-50 text-neutral-600 dark:border-neutral-800 dark:bg-neutral-950 dark:text-neutral-400">
              <tr>
                <th className="w-16 px-2.5 py-1.5 font-medium">Index</th>
                <th className="px-2.5 py-1.5 font-medium">Value</th>
                <th className="px-2.5 py-1.5 text-right font-medium">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-neutral-200 dark:divide-neutral-800">
              {elements.map((item) => {
                const isEditing = editingIndex === item.index
                const isExpanded = expandedIndices.has(item.index)
                return (
                  <Fragment key={item.index}>
                    <tr>
                      <td className="px-2.5 py-1.5 font-mono text-neutral-500 dark:text-neutral-400">
                        {`#${item.index}`}
                      </td>
                      <td className="break-all px-2.5 py-1.5 font-mono">
                        {isEditing ? (
                          <input
                            type="text"
                            aria-label={`Edit value at index ${item.index}`}
                            value={editingValue}
                            onChange={(event) => setEditingValue(event.target.value)}
                            className="w-full rounded border border-neutral-300 bg-white px-2 py-0.5 font-mono dark:border-neutral-700 dark:bg-neutral-900"
                          />
                        ) : (
                          item.value
                        )}
                      </td>
                      <td className="whitespace-nowrap px-2.5 py-1.5 text-right">
                        <div className="inline-flex items-center gap-1">
                          {isEditing ? (
                            <>
                              <button
                                type="button"
                                disabled={isMutating}
                                aria-label={`Save index ${item.index}`}
                                onClick={() => handleSaveEdit(item.index)}
                                className="rounded bg-neutral-900 px-2 py-0.5 text-white hover:bg-neutral-800 dark:bg-neutral-100 dark:text-neutral-900"
                              >
                                Save
                              </button>
                              <button
                                type="button"
                                aria-label={`Cancel editing index ${item.index}`}
                                onClick={() => {
                                  setEditingIndex(null)
                                  setEditingValue('')
                                }}
                                className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                              >
                                Cancel
                              </button>
                            </>
                          ) : (
                            <>
                              <button
                                type="button"
                                aria-label={`${isExpanded ? 'Collapse' : 'Expand'} element at index ${item.index}`}
                                onClick={() => toggleExpanded(item.index)}
                                className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                              >
                                {isExpanded ? 'Hide' : 'Inspect'}
                              </button>
                              <button
                                type="button"
                                aria-label={`Copy element at index ${item.index}`}
                                onClick={() => void handleCopyValue(item.value)}
                                className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                              >
                                Copy
                              </button>
                              {!readOnly && (
                                <>
                                  <button
                                    type="button"
                                    aria-label={`Edit element at index ${item.index}`}
                                    onClick={() => {
                                      setEditingIndex(item.index)
                                      setEditingValue(item.value)
                                    }}
                                    className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                                  >
                                    Edit
                                  </button>
                                  <button
                                    type="button"
                                    disabled={isMutating}
                                    aria-label={`Remove element at index ${item.index}`}
                                    onClick={() => onRemoveElement(item.value)}
                                    className="rounded bg-red-600 px-2 py-0.5 text-white hover:bg-red-700 disabled:opacity-50"
                                  >
                                    Remove
                                  </button>
                                </>
                              )}
                            </>
                          )}
                        </div>
                      </td>
                    </tr>
                    {isExpanded && (
                      <tr className="bg-neutral-50/70 dark:bg-neutral-950/50">
                        <td colSpan={3} className="px-3 py-2">
                          <ValueInspector label={`#${item.index}`} value={item.value} />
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
            {isFetchingNextPage ? 'Loading more elements…' : 'Load More Elements'}
          </button>
        </div>
      )}
    </div>
  )
}
