import { Fragment, type FormEvent, useState } from 'react'
import { useClipboardCopy } from '@/hooks/useClipboardCopy'
import { useExpandableSet } from '@/hooks/useExpandableSet'
import { formatBytes } from '@/lib/formatters'
import { KeyEditorPatternFilter } from './KeyEditorPatternFilter'
import { ValueInspector } from './ValueInspector'

export interface SetEditorProps {
  members: string[]
  size: number
  memoryUsageBytes: number
  hasMore: boolean
  isLoading: boolean
  isFetchingNextPage: boolean
  isMutating: boolean
  readOnly: boolean
  onApplyPattern: (pattern: string) => void
  onAddMember: (member: string) => void
  onRemoveMember: (member: string) => void
  onLoadMore: () => void
}

export function SetEditor({
  members,
  size,
  memoryUsageBytes,
  hasMore,
  isLoading,
  isFetchingNextPage,
  isMutating,
  readOnly,
  onApplyPattern,
  onAddMember,
  onRemoveMember,
  onLoadMore,
}: SetEditorProps) {
  const [memberInput, setMemberInput] = useState('')
  const expandedMembers = useExpandableSet<string>()
  const copyToClipboard = useClipboardCopy()

  const handleAddSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const trimmedMember = memberInput.trim()
    if (!trimmedMember) {
      return
    }
    onAddMember(trimmedMember)
    setMemberInput('')
  }

  return (
    <div className="flex min-h-0 flex-1 flex-col gap-3 text-xs">
      <div className="flex shrink-0 flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-neutral-600 dark:text-neutral-400">
          <span>{`Members: ${size}`}</span>
          <span>•</span>
          <span>{`Memory: ${formatBytes(memoryUsageBytes)}`}</span>
        </div>
        <KeyEditorPatternFilter
          ariaLabel="Filter set members"
          placeholder="Member pattern (*)"
          onApplyPattern={onApplyPattern}
        />
      </div>

      {!readOnly && (
        <form
          onSubmit={handleAddSubmit}
          aria-label="Add set member form"
          className="flex shrink-0 items-center gap-2 rounded border border-neutral-200 bg-neutral-50 p-2.5 dark:border-neutral-800 dark:bg-neutral-950/40"
        >
          <input
            type="text"
            aria-label="New set member"
            value={memberInput}
            onChange={(event) => setMemberInput(event.target.value)}
            placeholder="New member value"
            className="flex-1 rounded border border-neutral-300 bg-white px-2 py-1 font-mono dark:border-neutral-700 dark:bg-neutral-900"
          />
          <button
            type="submit"
            disabled={!memberInput.trim() || isMutating}
            className="rounded bg-neutral-900 px-2.5 py-1 font-medium text-white hover:bg-neutral-800 disabled:cursor-not-allowed disabled:opacity-50 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Add Member
          </button>
        </form>
      )}

      {isLoading ? (
        <p>Loading set members…</p>
      ) : members.length === 0 ? (
        <p className="text-neutral-500 dark:text-neutral-400">No set members match the filter.</p>
      ) : (
        <div className="min-h-0 flex-1 overflow-x-auto overflow-y-auto rounded border border-neutral-200 dark:border-neutral-800">
          <table className="w-full text-left">
            <thead className="sticky top-0 z-10 border-b bg-neutral-50 text-neutral-600 dark:border-neutral-800 dark:bg-neutral-950 dark:text-neutral-400">
              <tr>
                <th className="px-2.5 py-1.5 font-medium">Member</th>
                <th className="px-2.5 py-1.5 text-right font-medium">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-neutral-200 dark:divide-neutral-800">
              {members.map((member) => {
                const isExpanded = expandedMembers.has(member)
                return (
                  <Fragment key={member}>
                    <tr>
                      <td className="break-all px-2.5 py-1.5 font-mono">{member}</td>
                      <td className="whitespace-nowrap px-2.5 py-1.5 text-right">
                        <div className="inline-flex items-center gap-1">
                          <button
                            type="button"
                            aria-label={`${isExpanded ? 'Collapse' : 'Expand'} member ${member}`}
                            onClick={() => expandedMembers.toggle(member)}
                            className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                          >
                            {isExpanded ? 'Hide' : 'Inspect'}
                          </button>
                          <button
                            type="button"
                            aria-label={`Copy member ${member}`}
                            onClick={() =>
                              void copyToClipboard(
                                member,
                                'Copied member to clipboard',
                                'Failed to copy member to clipboard',
                              )
                            }
                            className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                          >
                            Copy
                          </button>
                          {!readOnly && (
                            <button
                              type="button"
                              disabled={isMutating}
                              aria-label={`Remove member ${member}`}
                              onClick={() => onRemoveMember(member)}
                              className="rounded bg-red-600 px-2 py-0.5 text-white hover:bg-red-700 disabled:opacity-50"
                            >
                              Remove
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                    {isExpanded && (
                      <tr className="bg-neutral-50/70 dark:bg-neutral-950/50">
                        <td colSpan={2} className="px-3 py-2">
                          <ValueInspector label={member} value={member} />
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
            {isFetchingNextPage ? 'Loading more members…' : 'Load More Members'}
          </button>
        </div>
      )}
    </div>
  )
}
