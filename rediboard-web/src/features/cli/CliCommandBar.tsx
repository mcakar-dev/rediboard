import type { CliCommandSpec } from './cliCatalog'

interface CliCommandBarProps {
  promptLabel: string
  commandInput: string
  isPending: boolean
  pendingKeysCommand: string | null
  suggestions: CliCommandSpec[]
  activeSpec: CliCommandSpec | null
  onChangeInput: (value: string) => void
  onKeyDown: (event: React.KeyboardEvent<HTMLInputElement>) => void
  onSubmit: (event: React.FormEvent<HTMLFormElement>) => void
  onConfirmKeys: (command: string) => void
  onCancelKeys: () => void
}

export function CliCommandBar({
  promptLabel,
  commandInput,
  isPending,
  pendingKeysCommand,
  suggestions,
  activeSpec,
  onChangeInput,
  onKeyDown,
  onSubmit,
  onConfirmKeys,
  onCancelKeys,
}: CliCommandBarProps) {
  return (
    <>
      {pendingKeysCommand && (
        <div
          role="region"
          aria-label="KEYS Command Warning"
          className="flex items-center justify-between gap-3 border-t border-amber-300 bg-amber-50 px-4 py-2.5 text-xs dark:border-amber-800 dark:bg-amber-950/40"
        >
          <span className="text-amber-800 dark:text-amber-200">
            <strong>Warning:</strong> <code>KEYS</code> scans the entire keyspace in O(N) and can
            block production Redis. Prefer <code>SCAN 0 MATCH ...</code> instead.
          </span>
          <div className="flex shrink-0 items-center gap-2">
            <button
              type="button"
              onClick={onCancelKeys}
              className="rounded border px-2.5 py-1 text-xs dark:border-neutral-700"
            >
              Cancel
            </button>
            <button
              type="button"
              onClick={() => onConfirmKeys(pendingKeysCommand)}
              className="rounded bg-amber-600 px-2.5 py-1 text-xs font-medium text-white hover:bg-amber-700"
            >
              Run KEYS Anyway
            </button>
          </div>
        </div>
      )}

      <div className="border-t px-4 py-2.5 dark:border-neutral-700">
        {suggestions.length > 0 && (
          <div data-testid="cli-autocomplete-list" className="mb-2 flex flex-wrap items-center gap-1.5">
            {suggestions.map((spec) => (
              <button
                key={spec.name}
                type="button"
                onClick={() => onChangeInput(`${spec.name} `)}
                className="rounded border bg-neutral-50 px-2 py-0.5 font-mono text-xs hover:border-blue-500 dark:border-neutral-700 dark:bg-neutral-800"
              >
                <span className="font-semibold text-blue-600 dark:text-blue-400">{spec.name}</span>
                <span className="ml-1.5 text-[10px] text-neutral-500">{spec.summary}</span>
              </button>
            ))}
          </div>
        )}
        {activeSpec && (
          <div data-testid="cli-syntax-hint" className="mb-1.5 font-mono text-xs text-neutral-500">
            Syntax: <span className="text-neutral-700 dark:text-neutral-300">{activeSpec.syntax}</span> —{' '}
            {activeSpec.summary}
          </div>
        )}
        <form onSubmit={onSubmit} className="flex items-center gap-2">
          <span className="select-none font-mono text-xs font-semibold text-blue-600 dark:text-blue-400">
            {promptLabel}&gt;
          </span>
          <input
            type="text"
            aria-label="Redis CLI Command Input"
            value={commandInput}
            onChange={(e) => onChangeInput(e.target.value)}
            onKeyDown={onKeyDown}
            placeholder="Type a Redis command (e.g. PING, SCAN 0 COUNT 10, GET key) · ↑/↓ History · Tab Autocomplete"
            className="flex-1 rounded border px-3 py-1.5 font-mono text-xs focus:border-red-500 dark:border-neutral-700 dark:bg-neutral-800"
          />
          <button
            type="submit"
            disabled={!commandInput.trim() || isPending}
            className="rounded-md bg-red-600 px-3.5 py-1.5 text-xs font-medium text-white hover:bg-red-700 disabled:opacity-40"
          >
            Execute
          </button>
        </form>
      </div>
    </>
  )
}
