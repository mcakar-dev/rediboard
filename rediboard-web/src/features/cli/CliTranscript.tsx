import type { CliResultValue } from '@/api/types'

export const MAX_RENDERED_ARRAY_ITEMS = 100

export interface CliTranscriptEntry {
  id: string
  promptLabel: string
  command: string
  executionTimeMs?: number
  result?: CliResultValue
  blockedMessage?: string
  errorCode?: string
}

interface CliTranscriptProps {
  entries: CliTranscriptEntry[]
  promptLabel: string
  isReadOnly: boolean
  onSelectExample: (command: string) => void
}

function RespValueNode({ node, depth = 0 }: { node: CliResultValue; depth?: number }) {
  if (node.type === 'nil') {
    return <span className="italic text-[var(--color-text-muted)]">(nil)</span>
  }
  if (node.type === 'status') {
    return <span className="text-[var(--color-success)]">{String(node.value)}</span>
  }
  if (node.type === 'integer') {
    return <span className="text-[#fbbf24]">{`(integer) ${String(node.value)}`}</span>
  }
  if (node.type === 'double') {
    return <span className="text-[#fbbf24]">{`(double) ${String(node.value)}`}</span>
  }
  if (node.type === 'error') {
    return <span className="text-[var(--color-danger)]">{`(error) ${String(node.value)}`}</span>
  }
  if (node.type === 'array') {
    const items = node.value as CliResultValue[]
    if (items.length === 0) {
      return <span className="italic text-[var(--color-text-muted)]">(empty array)</span>
    }
    const visibleItems = items.slice(0, MAX_RENDERED_ARRAY_ITEMS)
    const hiddenCount = items.length - visibleItems.length
    return (
      <ol className={depth > 0 ? 'space-y-0.5 pl-4' : 'space-y-0.5'}>
        {visibleItems.map((item, idx) => (
          <li key={idx} className="flex items-start gap-2">
            <span className="select-none text-[var(--color-text-muted)]">{idx + 1})</span>
            <div className="min-w-0 flex-1 break-all">
              <RespValueNode node={item} depth={depth + 1} />
            </div>
          </li>
        ))}
        {hiddenCount > 0 && (
          <li className="italic text-[var(--color-text-muted)]">
            {`... (${hiddenCount} more items truncated)`}
          </li>
        )}
      </ol>
    )
  }
  const strValue = String(node.value)
  if (strValue.includes('\n')) {
    return (
      <pre className="whitespace-pre-wrap break-all text-[var(--color-text-primary)]">
        {strValue}
      </pre>
    )
  }
  return <span className="text-[#93c5fd]">{`"${strValue}"`}</span>
}

export function CliTranscript({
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
        className="flex flex-1 flex-col items-center justify-center p-8 text-center"
      >
        <div className="max-w-md space-y-3">
          <div className="font-mono text-[13px] font-semibold text-[var(--color-text-primary)]">
            Interactive Redis CLI — {promptLabel}
          </div>
          <p className="text-[12px] text-[var(--color-text-secondary)]">
            Execute Redis commands with structured RESP output, ArrowUp/ArrowDown history, and safety
            guardrails. Dangerous commands (FLUSHALL, SHUTDOWN, DEBUG, LUA/EVAL) are blocked automatically.
          </p>
          <div className="flex flex-wrap items-center justify-center gap-1.5 pt-2">
            {examples.map((cmd) => (
              <button
                key={cmd}
                type="button"
                onClick={() => onSelectExample(cmd)}
                className="rounded border border-[var(--color-border-subtle)] bg-[var(--color-bg-elevated)] px-2.5 py-1 font-mono text-[11px] text-[var(--color-text-secondary)] transition-colors hover:border-[var(--color-accent)] hover:text-[var(--color-text-primary)]"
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
      className="flex-1 space-y-3 overflow-y-auto p-4 font-mono text-[12px]"
    >
      {entries.map((entry) => (
        <div
          key={entry.id}
          data-testid="cli-transcript-entry"
          className="space-y-1 border-b border-[var(--color-border-muted)] pb-2.5 last:border-b-0"
        >
          <div className="flex items-center justify-between gap-2">
            <div className="min-w-0 flex-1 break-all">
              <span className="mr-2 select-none text-[var(--color-accent)]">
                {entry.promptLabel}&gt;
              </span>
              <span className="font-semibold text-[var(--color-text-primary)]">{entry.command}</span>
            </div>
            {entry.executionTimeMs !== undefined && (
              <span className=" shrink-0 text-[10px] text-[var(--color-text-muted)]">
                {entry.executionTimeMs} ms
              </span>
            )}
          </div>
          {entry.blockedMessage ? (
            <div
              role="alert"
              className="rounded border border-[var(--color-danger)]/40 bg-[var(--color-danger-muted)] px-2.5 py-1.5 text-[11px] text-[var(--color-danger)]"
            >
              <span className="font-semibold">{`[${entry.errorCode}]`}</span>{' '}
              <span>{entry.blockedMessage}</span>
            </div>
          ) : (
            <div className="pl-4">
              <RespValueNode node={entry.result!} />
            </div>
          )}
        </div>
      ))}
    </div>
  )
}
