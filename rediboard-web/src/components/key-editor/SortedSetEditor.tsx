import { Fragment, type FormEvent, useState } from 'react'
import type { ScoredMember } from '@/api/types'
import { useClipboardCopy } from '@/hooks/useClipboardCopy'
import { useExpandableSet } from '@/hooks/useExpandableSet'
import { formatBytes } from '@/lib/formatters'
import { KeyEditorPatternFilter } from './KeyEditorPatternFilter'
import { ValueInspector } from './ValueInspector'

export interface SortedSetEditorProps {
  members: ScoredMember[]
  size: number
  memoryUsageBytes: number
  hasMore: boolean
  isLoading: boolean
  isFetchingNextPage: boolean
  isMutating: boolean
  readOnly: boolean
  onApplyPattern: (pattern: string) => void
  onUpsertMember: (member: string, score: number) => void
  onRemoveMember: (member: string) => void
  onLoadMore: () => void
}

export function SortedSetEditor({
  members,
  size,
  memoryUsageBytes,
  hasMore,
  isLoading,
  isFetchingNextPage,
  isMutating,
  readOnly,
  onApplyPattern,
  onUpsertMember,
  onRemoveMember,
  onLoadMore,
}: SortedSetEditorProps) {
  const [memberInput, setMemberInput] = useState('')
  const [scoreInput, setScoreInput] = useState('0')
  const expandedMembers = useExpandableSet<string>()
  const copyToClipboard = useClipboardCopy()

  const parsedScore = Number(scoreInput)
  const isScoreValid = scoreInput.trim() !== '' && Number.isFinite(parsedScore)

  const handleUpsertSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const trimmedMember = memberInput.trim()
    if (!trimmedMember || !isScoreValid) {
      return
    }
    onUpsertMember(trimmedMember, parsedScore)
    setMemberInput('')
    setScoreInput('0')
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
          ariaLabel="Filter sorted set members"
          placeholder="Member pattern (*)"
          onApplyPattern={onApplyPattern}
        />
      </div>

      {!readOnly && (
        <form
          onSubmit={handleUpsertSubmit}
          aria-label="Upsert sorted set member form"
          className="grid shrink-0 grid-cols-1 gap-2 rounded border border-neutral-200 bg-neutral-50 p-2.5 sm:grid-cols-5 dark:border-neutral-800 dark:bg-neutral-950/40"
        >
          <input
            type="text"
            aria-label="Sorted set member"
            value={memberInput}
            onChange={(event) => setMemberInput(event.target.value)}
            placeholder="Member value"
            className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono sm:col-span-2 dark:border-neutral-700 dark:bg-neutral-900"
          />
          <input
            type="number"
            step="any"
            aria-label="Sorted set score"
            value={scoreInput}
            onChange={(event) => setScoreInput(event.target.value)}
            placeholder="Score (0)"
            className="rounded border border-neutral-300 bg-white px-2 py-1 font-mono sm:col-span-2 dark:border-neutral-700 dark:bg-neutral-900"
          />
          <button
            type="submit"
            disabled={!memberInput.trim() || !isScoreValid || isMutating}
            className="rounded bg-neutral-900 px-2.5 py-1 font-medium text-white hover:bg-neutral-800 disabled:cursor-not-allowed disabled:opacity-50 dark:bg-neutral-100 dark:text-neutral-900 dark:hover:bg-neutral-200"
          >
            Save Member
          </button>
        </form>
      )}

      {isLoading ? (
        <p>Loading sorted set members…</p>
      ) : members.length === 0 ? (
        <p className="text-neutral-500 dark:text-neutral-400">
          No sorted set members match the filter.
        </p>
      ) : (
        <div className="min-h-0 flex-1 overflow-x-auto overflow-y-auto rounded border border-neutral-200 dark:border-neutral-800">
          <table className="w-full text-left">
            <thead className="sticky top-0 z-10 border-b bg-neutral-50 text-neutral-600 dark:border-neutral-800 dark:bg-neutral-950 dark:text-neutral-400">
              <tr>
                <th className="px-2.5 py-1.5 font-medium">Member</th>
                <th className="px-2.5 py-1.5 font-medium">Score</th>
                <th className="px-2.5 py-1.5 text-right font-medium">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-neutral-200 dark:divide-neutral-800">
              {members.map((entry) => {
                const isExpanded = expandedMembers.has(entry.member)
                return (
                  <Fragment key={entry.member}>
                    <tr>
                      <td className="break-all px-2.5 py-1.5 font-mono font-medium">
                        {entry.member}
                      </td>
                      <td className="px-2.5 py-1.5 font-mono">{entry.score}</td>
                      <td className="whitespace-nowrap px-2.5 py-1.5 text-right">
                        <div className="inline-flex items-center gap-1">
                          <button
                            type="button"
                            aria-label={`${isExpanded ? 'Collapse' : 'Expand'} member ${entry.member}`}
                            onClick={() => expandedMembers.toggle(entry.member)}
                            className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                          >
                            {isExpanded ? 'Hide' : 'Inspect'}
                          </button>
                          <button
                            type="button"
                            aria-label={`Copy member ${entry.member}`}
                            onClick={() =>
                              void copyToClipboard(
                                entry.member,
                                'Copied sorted set member to clipboard',
                                'Failed to copy member to clipboard',
                              )
                            }
                            className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                          >
                            Copy
                          </button>
                          {!readOnly && (
                            <>
                              <button
                                type="button"
                                aria-label={`Edit score for ${entry.member}`}
                                onClick={() => {
                                  setMemberInput(entry.member)
                                  setScoreInput(String(entry.score))
                                }}
                                className="rounded border border-neutral-300 px-2 py-0.5 hover:bg-neutral-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
                              >
                                Edit
                              </button>
                              <button
                                type="button"
                                disabled={isMutating}
                                aria-label={`Remove member ${entry.member}`}
                                onClick={() => onRemoveMember(entry.member)}
                                className="rounded bg-red-600 px-2 py-0.5 text-white hover:bg-red-700 disabled:opacity-50"
                              >
                                Remove
                              </button>
                            </>
                          )}
                        </div>
                      </td>
                    </tr>
                    {isExpanded && (
                      <tr className="bg-neutral-50/70 dark:bg-neutral-950/50">
                        <td colSpan={3} className="px-3 py-2">
                          <ValueInspector label={entry.member} value={entry.member} />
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
