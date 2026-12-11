import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { useExecuteCliCommand } from '@/hooks/useCli'
import { useInstances } from '@/hooks/useInstances'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import { isValidDatabaseIndex, useInstanceStore } from '@/stores/instanceStore'
import { CliCommandBar } from './CliCommandBar'
import {
  appendCliHistory,
  extractCommandRisk,
  extractErrorCode,
  filterCommandSuggestions,
  findCommandSpec,
  loadCliHistory,
} from './cliCatalog'
import { CliTranscript, type CliTranscriptEntry } from './CliTranscript'

export const MAX_TRANSCRIPT_ENTRIES = 50

function CliWorkspace({
  activeInstanceId,
  activeDatabase,
  promptLabel,
  isReadOnly,
}: {
  activeInstanceId: string
  activeDatabase: number
  promptLabel: string
  isReadOnly: boolean
}) {
  const [entries, setEntries] = useState<CliTranscriptEntry[]>([])
  const [commandInput, setCommandInput] = useState('')
  const [history, setHistory] = useState<string[]>(() => loadCliHistory(activeInstanceId, activeDatabase))
  const [historyIndex, setHistoryIndex] = useState<number>(-1)
  const [pendingKeysCommand, setPendingKeysCommand] = useState<string | null>(null)
  const [pendingConfirm, setPendingConfirm] = useState<{
    kind: 'FLUSHDB' | 'EXPENSIVE'
    command: string
  } | null>(null)
  const entryCounterRef = useRef(0)
  const executeMutation = useExecuteCliCommand(activeInstanceId, activeDatabase)

  const suggestions = useMemo(() => filterCommandSuggestions(commandInput), [commandInput])
  const activeSpec = useMemo(() => findCommandSpec(commandInput), [commandInput])

  function appendEntry(entry: CliTranscriptEntry) {
    setEntries((prev) => [...prev, entry].slice(-MAX_TRANSCRIPT_ENTRIES))
  }

  function dispatchCommand(rawCommand: string, acknowledgeWarning: boolean) {
    const trimmed = rawCommand.trim()
    setHistory((prev) => appendCliHistory(activeInstanceId, activeDatabase, prev, trimmed))
    setHistoryIndex(-1)
    setCommandInput('')
    setPendingKeysCommand(null)
    setPendingConfirm(null)
    entryCounterRef.current += 1
    const entryId = `cli-${entryCounterRef.current}`

    executeMutation.mutate(
      { command: trimmed, acknowledgeWarning },
      {
        onSuccess: (res) => {
          appendEntry({
            id: entryId,
            promptLabel,
            command: res.command,
            executionTimeMs: res.executionTimeMs,
            result: res.result,
            metadataDegraded: res.metadataDegraded,
          })
        },
        onError: (err) => {
          const commandRisk = extractCommandRisk(err)
          if (commandRisk === 'KEYS') {
            setPendingKeysCommand(trimmed)
            return
          }
          if (commandRisk === 'FLUSHDB' || commandRisk === 'EXPENSIVE') {
            setPendingConfirm({ kind: commandRisk, command: trimmed })
            return
          }
          const errorCode = extractErrorCode(err)
          const blockedMessage =
            err instanceof Error && err.message ? err.message : 'Command execution failed'
          appendEntry({ id: entryId, promptLabel, command: trimmed, errorCode, blockedMessage })
        },
      },
    )
  }

  function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const trimmed = commandInput.trim()
    if (!trimmed || executeMutation.isPending) {
      return
    }
    dispatchCommand(trimmed, false)
  }

  function handleKeyDown(event: React.KeyboardEvent<HTMLInputElement>) {
    if (event.key === 'ArrowUp' && history.length > 0) {
      event.preventDefault()
      const nextIdx = Math.min(historyIndex + 1, history.length - 1)
      setHistoryIndex(nextIdx)
      setCommandInput(history[nextIdx]!)
    } else if (event.key === 'ArrowDown' && historyIndex >= 0) {
      event.preventDefault()
      const nextIdx = historyIndex - 1
      setHistoryIndex(nextIdx)
      setCommandInput(nextIdx >= 0 ? history[nextIdx]! : '')
    } else if (event.key === 'Tab' && suggestions.length > 0) {
      event.preventDefault()
      setCommandInput(`${suggestions[0]!.name} `)
    }
  }

  return (
    <section
      aria-label="CLI Console Workspace"
      className="flex h-full flex-col rounded-lg border bg-white dark:border-neutral-700 dark:bg-neutral-900"
    >
      <header className="flex items-center justify-between border-b px-4 py-2.5 dark:border-neutral-700">
        <div className="flex items-center gap-2.5">
          <h1 className="text-sm font-semibold">CLI Console</h1>
          <span className="rounded bg-neutral-100 px-2 py-0.5 font-mono text-xs text-neutral-600 dark:bg-neutral-800 dark:text-neutral-300">
            {promptLabel}
          </span>
          {isReadOnly && (
            <span
              data-testid="cli-readonly-badge"
              className="rounded bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-800 dark:bg-amber-900/40 dark:text-amber-300"
            >
              Read-Only Mode
            </span>
          )}
        </div>
        <button
          type="button"
          onClick={() => setEntries([])}
          disabled={entries.length === 0}
          className="rounded border px-2.5 py-1 text-xs font-medium hover:bg-neutral-100 disabled:opacity-40 dark:border-neutral-700 dark:hover:bg-neutral-800"
        >
          Clear Console
        </button>
      </header>

      <CliTranscript
        entries={entries}
        promptLabel={promptLabel}
        isReadOnly={isReadOnly}
        onSelectExample={setCommandInput}
      />

      <CliCommandBar
        promptLabel={promptLabel}
        commandInput={commandInput}
        isPending={executeMutation.isPending}
        pendingKeysCommand={pendingKeysCommand}
        suggestions={suggestions}
        activeSpec={activeSpec}
        onChangeInput={setCommandInput}
        onKeyDown={handleKeyDown}
        onSubmit={handleSubmit}
        onConfirmKeys={(cmd) => dispatchCommand(cmd, true)}
        onCancelKeys={() => setPendingKeysCommand(null)}
      />

      <ConfirmDialog
        open={pendingConfirm !== null}
        title={
          pendingConfirm?.kind === 'FLUSHDB'
            ? 'Confirm FLUSHDB Execution'
            : 'Confirm O(N) Command Execution'
        }
        message={
          pendingConfirm?.kind === 'FLUSHDB'
            ? `Are you sure you want to execute "${pendingConfirm.command}" on ${promptLabel}? This permanently deletes all keys in db${activeDatabase}.`
            : `Command "${pendingConfirm ? pendingConfirm.command : ''}" runs in O(N) complexity and may stall Redis on large collections. Prefer bounded alternatives (HSCAN/SSCAN/ZSCAN or bounded ranges), or confirm execution.`
        }
        confirmLabel={pendingConfirm?.kind === 'FLUSHDB' ? 'Flush Database' : 'Run Anyway'}
        onConfirm={() => dispatchCommand(pendingConfirm!.command, true)}
        onCancel={() => setPendingConfirm(null)}
      />
    </section>
  )
}

export function CliConsoleView() {
  const { instanceId: routeInstanceId, db: routeDb } = useParams<{ instanceId?: string; db?: string }>()
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)
  const setActiveInstanceId = useInstanceStore((state) => state.setActiveInstanceId)
  const setActiveDatabase = useInstanceStore((state) => state.setActiveDatabase)
  const parsedRouteDb = routeDb !== undefined ? Number(routeDb) : Number.NaN
  const hasValidRouteDb = isValidDatabaseIndex(parsedRouteDb)

  useEffect(() => {
    const state = useInstanceStore.getState()
    if (routeInstanceId && routeInstanceId !== state.activeInstanceId) {
      setActiveInstanceId(routeInstanceId)
    }
    if (hasValidRouteDb && parsedRouteDb !== state.activeDatabase) {
      setActiveDatabase(parsedRouteDb)
    }
  }, [routeInstanceId, hasValidRouteDb, parsedRouteDb, setActiveInstanceId, setActiveDatabase])

  const resolvedInstanceId = routeInstanceId ?? activeInstanceId
  const resolvedDatabase = hasValidRouteDb ? parsedRouteDb : activeDatabase
  const { data: instances } = useInstances()
  const {
    data: systemConfig,
    isPending: isConfigPending,
    isError: isConfigError,
    refetch: refetchConfig,
  } = useSystemConfig()

  if (isConfigPending) {
    return (
      <div className="rounded-lg border bg-white p-8 text-center dark:border-neutral-700 dark:bg-neutral-900">
        <p className="text-sm text-neutral-500">Loading CLI configuration…</p>
      </div>
    )
  }

  if (isConfigError) {
    return (
      <div
        role="alert"
        className="rounded-lg border border-red-200 bg-red-50 p-6 text-center text-sm text-red-700 dark:border-red-800 dark:bg-red-950/40 dark:text-red-300"
      >
        <p className="font-medium">Failed to load CLI configuration.</p>
        <button
          type="button"
          onClick={() => void refetchConfig()}
          className="mt-3 rounded bg-red-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-red-700"
        >
          Retry
        </button>
      </div>
    )
  }

  if (!systemConfig.cliEnabled) {
    return (
      <div className="rounded-lg border bg-white p-8 text-center dark:border-neutral-700 dark:bg-neutral-900">
        <h2 className="text-lg font-semibold">CLI Console Disabled</h2>
        <p className="mt-1 text-sm text-neutral-500">
          The CLI console has been disabled by the server configuration.
        </p>
        <Link
          to="/instances"
          className="mt-4 inline-block rounded bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700"
        >
          Go to Instances
        </Link>
      </div>
    )
  }

  if (!resolvedInstanceId) {
    return (
      <div className="rounded-lg border bg-white p-8 text-center dark:border-neutral-700 dark:bg-neutral-900">
        <h2 className="text-lg font-semibold">No Redis Instance Selected</h2>
        <p className="mt-1 text-sm text-neutral-500">
          Select an instance in the header or from the Instances page to open the CLI console.
        </p>
        <Link
          to="/instances"
          className="mt-4 inline-block rounded bg-blue-600 px-4 py-2 text-sm font-medium text-white hover:bg-blue-700"
        >
          Go to Instances
        </Link>
      </div>
    )
  }

  const activeInstance = instances?.find((inst) => inst.id === resolvedInstanceId)
  const promptLabel = `${activeInstance ? `${activeInstance.host}:${activeInstance.port}` : resolvedInstanceId}[db${resolvedDatabase}]`

  return (
    <CliWorkspace
      key={`${resolvedInstanceId}:${resolvedDatabase}`}
      activeInstanceId={resolvedInstanceId}
      activeDatabase={resolvedDatabase}
      promptLabel={promptLabel}
      isReadOnly={Boolean(activeInstance?.readOnly)}
    />
  )
}
