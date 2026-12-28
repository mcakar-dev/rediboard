import { memo } from 'react'
import type { CliResultValue } from '@/api/types'

export const MAX_RENDERED_ARRAY_ITEMS = 100
export const MAX_RENDERED_NODES = 500
export const MAX_RENDERED_STRING_CHARS = 10_000

export interface CliTranscriptEntry {
  id: string
  promptLabel: string
  command: string
  executionTimeMs?: number
  result?: CliResultValue
  metadataDegraded?: boolean
  blockedMessage?: string
  errorCode?: string
}

interface CliTranscriptProps {
  entries: CliTranscriptEntry[]
  promptLabel: string
  isReadOnly: boolean
  onSelectExample: (command: string) => void
}

type BoundedNode =
  | { type: Exclude<CliResultValue['type'], 'array'>; value: string | number | null }
  | { type: 'array'; items: BoundedNode[]; truncatedCount: number; budgetExhausted: boolean }

function formatBoundedString(raw: string): string {
  if (raw.length <= MAX_RENDERED_STRING_CHARS) {
    return raw
  }
  const omittedCount = raw.length - MAX_RENDERED_STRING_CHARS
  return `${raw.slice(0, MAX_RENDERED_STRING_CHARS)}... (${omittedCount} more chars truncated)`
}

function boundRespTree(node: CliResultValue, budget: { remaining: number }): BoundedNode {
  if (node.type !== 'array') {
    return { type: node.type, value: node.value as string | number | null }
  }
  const items = node.value as CliResultValue[]
  if (items.length === 0) {
    return { type: 'array', items: [], truncatedCount: 0, budgetExhausted: false }
  }
  const cap = Math.min(items.length, MAX_RENDERED_ARRAY_ITEMS)
  const boundedItems: BoundedNode[] = []
  let budgetExhausted = false
  for (let idx = 0; idx < cap; idx += 1) {
    if (budget.remaining <= 0) {
      budgetExhausted = true
      break
    }
    budget.remaining -= 1
    boundedItems.push(boundRespTree(items[idx]!, budget))
  }
  return {
    type: 'array',
    items: boundedItems,
    truncatedCount: items.length - boundedItems.length,
    budgetExhausted,
  }
}

function BoundedRespValueNode({ node, depth = 0 }: { node: BoundedNode; depth?: number }) {
  if (node.type === 'nil') {
    return <span className="italic text-neutral-500 dark:text-neutral-400">(nil)</span>
  }
  if (node.type === 'status') {
    return <span className="text-emerald-700 dark:text-emerald-400">{String(node.value)}</span>
  }
  if (node.type === 'integer') {
    return (
      <span className="text-amber-700 dark:text-amber-400">{`(integer) ${String(node.value)}`}</span>
    )
  }
  if (node.type === 'double') {
    return (
      <span className="text-amber-700 dark:text-amber-400">{`(double) ${String(node.value)}`}</span>
    )
  }
  if (node.type === 'error') {
    return <span className="text-red-700 dark:text-red-400">{`(error) ${String(node.value)}`}</span>
  }
  if (node.type === 'array') {
    if (node.items.length === 0) {
      return <span className="italic text-neutral-500 dark:text-neutral-400">(empty array)</span>
    }
    return (
      <ol className={depth > 0 ? 'space-y-0.5 pl-4' : 'space-y-0.5'}>
        {node.items.map((item, idx) => (
          <li key={idx} className="flex items-start gap-2">
            <span className="select-none text-neutral-500 dark:text-neutral-400">{idx + 1})</span>
            <div className="min-w-0 flex-1 break-all">
              <BoundedRespValueNode node={item} depth={depth + 1} />
            </div>
          </li>
        ))}
        {node.truncatedCount > 0 && (
          <li className="italic text-neutral-500 dark:text-neutral-400">
            {node.budgetExhausted
              ? `... (${node.truncatedCount} more items omitted at ${MAX_RENDERED_NODES}-node limit)`
              : `... (${node.truncatedCount} more items truncated)`}
          </li>
        )}
      </ol>
    )
  }
  const strValue = formatBoundedString(String(node.value))
  if (strValue.includes('\n')) {
    return (
      <pre className="whitespace-pre-wrap break-all text-neutral-900 dark:text-neutral-100">
        {strValue}
      </pre>
    )
  }
  return <span className="text-blue-700 dark:text-blue-300">{`"${strValue}"`}</span>
}

function RespValueNode({ node }: { node: CliResultValue }) {
  const boundedTree = boundRespTree(node, { remaining: MAX_RENDERED_NODES - 1 })
  return <BoundedRespValueNode node={boundedTree} />
}

const CliTranscriptEntryRow = memo(function CliTranscriptEntryRow({
  entry,
}: {
  entry: CliTranscriptEntry
}) {
  return (
    <div
      data-testid="cli-transcript-entry"
      className="space-y-1 border-b border-neutral-200 pb-2.5 last:border-b-0 dark:border-neutral-700"
    >
      <div className="flex items-center justify-between gap-2">
        <div className="min-w-0 flex-1 break-all">
          <span className="mr-2 select-none text-blue-700 dark:text-blue-400">
            {entry.promptLabel}&gt;
          </span>
          <span className="font-semibold text-neutral-900 dark:text-neutral-100">
            {entry.command}
          </span>
        </div>
        {entry.executionTimeMs !== undefined && (
          <span className="shrink-0 text-[10px] text-neutral-500 dark:text-neutral-400">
            {entry.executionTimeMs} ms
          </span>
        )}
      </div>
      {entry.metadataDegraded && (
        <div
          data-testid="cli-degraded-metadata-notice"
          className="text-[11px] text-amber-600 dark:text-amber-400"
        >
          Degraded safety catalog: Redis COMMAND introspection failed; baseline read-only policy applied.
        </div>
      )}
      {entry.blockedMessage ? (
        <div
          role="alert"
          className="rounded border border-red-300 bg-red-50 px-2.5 py-1.5 text-[11px] text-red-700 dark:border-red-800 dark:bg-red-950/40 dark:text-red-400"
        >
          <span className="font-semibold">{`[${entry.errorCode ?? 'ERROR'}]`}</span>{' '}
          <span>{entry.blockedMessage}</span>
        </div>
      ) : (
        <div className="pl-4">
          <RespValueNode node={entry.result!} />
        </div>
      )}
    </div>
  )
})

export const CliTranscript = memo(function CliTranscript({
  entries,
  promptLabel,
  isReadOnly,
  onSelectExample,
}: CliTranscriptProps) {
  if (entries.length === 0) {
    const examples = isReadOnly
      ? ['PING', 'DBSIZE', 'SCAN 0 COUNT 10', 'INFO server']
      : ['PING', 'DBSIZE', 'SCAN 0 COUNT 10', 'SET demo:key "Hello RediBoard"', 'GET demo:key']
    return (
      <div
        data-testid="cli-empty-state"
        className="flex flex-1 flex-col items-center justify-center bg-neutral-50/70 p-8 text-center dark:bg-neutral-950/60"
      >
        <div className="max-w-md space-y-3">
          <div className="font-mono text-[13px] font-semibold text-neutral-900 dark:text-neutral-100">
            Interactive Redis CLI — {promptLabel}
          </div>
          <p className="text-[12px] text-neutral-600 dark:text-neutral-300">
            Execute Redis commands with structured RESP output, ArrowUp/ArrowDown history, and safety
            guardrails. Dangerous commands (FLUSHALL, SHUTDOWN, DEBUG, LUA/EVAL) are blocked automatically.
          </p>
          <div className="flex flex-wrap items-center justify-center gap-1.5 pt-2">
            {examples.map((cmd) => (
              <button
                key={cmd}
                type="button"
                onClick={() => onSelectExample(cmd)}
                className="rounded border border-neutral-200 bg-neutral-50 px-2.5 py-1 font-mono text-[11px] text-neutral-600 transition-colors hover:border-blue-600 hover:text-neutral-900 dark:border-neutral-700 dark:bg-neutral-800 dark:text-neutral-300 dark:hover:border-blue-400 dark:hover:text-neutral-100"
              >
                {cmd}
              </button>
            ))}
          </div>
        </div>
      </div>
    )
  }

  return (
    <div
      data-testid="cli-transcript"
      className="flex-1 space-y-3 overflow-y-auto bg-neutral-50/70 p-4 font-mono text-[12px] dark:bg-neutral-950/60"
    >
      {entries.map((entry) => (
        <CliTranscriptEntryRow key={entry.id} entry={entry} />
      ))}
    </div>
  )
})
