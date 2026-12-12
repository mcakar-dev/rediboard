import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api/client'
import * as cliApi from '@/api/cli'
import * as instancesApi from '@/api/instances'
import * as configApi from '@/api/config'
import { useInstanceStore } from '@/stores/instanceStore'
import { CliConsoleView } from './CliConsoleView'
import { clearCliHistory } from './cliCatalog'
import {
  CliTranscript,
  MAX_RENDERED_ARRAY_ITEMS,
  MAX_RENDERED_NODES,
  MAX_RENDERED_STRING_CHARS,
} from './CliTranscript'
import { MAX_TRANSCRIPT_ENTRIES } from './CliConsoleView'

const MOCK_INSTANCES = [
  {
    id: 'local-redis',
    name: 'Local Redis',
    host: '127.0.0.1',
    port: 6379,
    readOnly: false,
    mode: 'STANDALONE' as const,
    status: 'CONNECTED' as const,
  },
  {
    id: 'ro-redis',
    name: 'Replica Redis',
    host: '127.0.0.1',
    port: 6380,
    readOnly: true,
    mode: 'STANDALONE' as const,
    status: 'CONNECTED' as const,
  },
]

function renderCliConsole(initialPath = '/cli') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route path="/cli" element={<CliConsoleView />} />
          <Route path="/instances/:instanceId/databases/:db/cli" element={<CliConsoleView />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('CliConsoleView', () => {
  beforeEach(() => {
    window.sessionStorage.clear()
    clearCliHistory()
    vi.restoreAllMocks()
    vi.spyOn(configApi, 'fetchSystemConfig').mockResolvedValue({ cliEnabled: true, version: '0.1.1' })
    vi.spyOn(instancesApi, 'fetchInstances').mockResolvedValue(MOCK_INSTANCES)
  })

  it('givenNoActiveInstance_whenRendered_thenDisplaysEmptyInstanceSelectionPrompt', async () => {
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })

    renderCliConsole('/cli')

    expect(await screen.findByText('No Redis Instance Selected')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Go to Instances' })).toHaveAttribute('href', '/instances')
  })

  it('givenRouteWithInstanceAndDb_whenRendered_thenSyncsStoreAndRendersReadOnlyBadgeAndExampleButtons', async () => {
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 0 })

    renderCliConsole('/instances/ro-redis/databases/3/cli')

    await waitFor(() => {
      expect(useInstanceStore.getState().activeInstanceId).toBe('ro-redis')
      expect(useInstanceStore.getState().activeDatabase).toBe(3)
    })

    expect(await screen.findByTestId('cli-readonly-badge')).toHaveTextContent('Read-Only Mode')
    const input = screen.getByLabelText('Redis CLI Command Input')
    await userEvent.click(screen.getByRole('button', { name: 'PING' }))
    expect(input).toHaveValue('PING')
  })

  it('givenAllRespValueTypesAndErrors_whenExecuted_thenRendersFormattedTranscriptAndSupportsClear', async () => {
    const user = userEvent.setup()
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 0 })

    const largeArrayItems = Array.from({ length: MAX_RENDERED_ARRAY_ITEMS + 3 }, (_, idx) => ({
      type: 'string' as const,
      value: `item-${idx}`,
    }))

    const executeSpy = vi
      .spyOn(cliApi, 'executeCliCommand')
      .mockResolvedValueOnce({
        command: 'PING',
        executionTimeMs: 1,
        result: { type: 'status', value: 'PONG' },
      })
      .mockResolvedValueOnce({
        command: 'GET missing',
        executionTimeMs: 1,
        result: { type: 'nil', value: null },
      })
      .mockResolvedValueOnce({
        command: 'INCR counter',
        executionTimeMs: 1,
        result: { type: 'integer', value: 42 },
      })
      .mockResolvedValueOnce({
        command: 'ZSCORE z m',
        executionTimeMs: 1,
        result: { type: 'double', value: 3.14 },
      })
      .mockResolvedValueOnce({
        command: 'GET line',
        executionTimeMs: 1,
        result: { type: 'string', value: 'single-line' },
      })
      .mockResolvedValueOnce({
        command: 'INFO server',
        executionTimeMs: 2,
        result: { type: 'string', value: '# Server\nredis_version:7.2.0' },
      })
      .mockResolvedValueOnce({
        command: 'LRANGE empty 0 -1',
        executionTimeMs: 1,
        result: { type: 'array', value: [] },
      })
      .mockResolvedValueOnce({
        command: 'SCAN 0',
        executionTimeMs: 2,
        result: {
          type: 'array',
          value: [
            { type: 'string', value: '0' },
            {
              type: 'array',
              value: [
                { type: 'string', value: 'user:1' },
                { type: 'error', value: 'WRONGTYPE Operation against a key' },
              ],
            },
          ],
        },
      })
      .mockResolvedValueOnce({
        command: 'LRANGE big 0 -1',
        executionTimeMs: 3,
        result: { type: 'array', value: largeArrayItems },
      })
      .mockRejectedValueOnce(
        new ApiError('Command FLUSHALL is blocked for safety.', 403, {
          error: 'BLOCKED_COMMAND',
          message: 'Command FLUSHALL is blocked for safety.',
          timestamp: '2026-11-15T00:00:00Z',
          path: '/api/instances/local-redis/databases/0/cli',
        }),
      )
      .mockRejectedValueOnce(new Error(''))
      .mockRejectedValueOnce('NonErrorRejection')

    renderCliConsole('/cli')

    const input = await screen.findByLabelText('Redis CLI Command Input')
    const commandsToRun = [
      'PING',
      'GET missing',
      'INCR counter',
      'ZSCORE z m',
      'GET line',
      'INFO server',
      'LRANGE empty 0 -1',
      'SCAN 0',
      'LRANGE big 0 -1',
      'FLUSHALL',
      'EMPTYERR',
      'FAILCMD',
    ]

    for (const cmd of commandsToRun) {
      await user.clear(input)
      await user.type(input, `${cmd}{Enter}`)
    }

    expect(executeSpy).toHaveBeenCalledTimes(12)
    expect(await screen.findByText('PONG')).toBeInTheDocument()
    expect(screen.getByText('(nil)')).toBeInTheDocument()
    expect(screen.getByText('(integer) 42')).toBeInTheDocument()
    expect(screen.getByText('(double) 3.14')).toBeInTheDocument()
    expect(screen.getByText('"single-line"')).toBeInTheDocument()
    expect(screen.getByText(/redis_version:7\.2\.0/)).toBeInTheDocument()
    expect(screen.getByText('(empty array)')).toBeInTheDocument()
    expect(screen.getByText('"user:1"')).toBeInTheDocument()
    expect(screen.getByText('(error) WRONGTYPE Operation against a key')).toBeInTheDocument()
    expect(screen.getByText('... (3 more items truncated)')).toBeInTheDocument()
    expect(screen.getByText('[BLOCKED_COMMAND]')).toBeInTheDocument()
    expect(screen.getAllByText('Command execution failed')).toHaveLength(2)
    expect(screen.getAllByText('[EXECUTION_FAILED]')).toHaveLength(2)

    await user.click(screen.getByRole('button', { name: 'Clear Console' }))
    expect(screen.getByTestId('cli-empty-state')).toBeInTheDocument()
  })

  it('givenAutocompleteHistoryAndRiskGates_whenInteracted_thenHandlesKeysWarningFlushDbModalAndHistoryNavigation', async () => {
    const user = userEvent.setup()
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 0 })

    const executeSpy = vi.spyOn(cliApi, 'executeCliCommand').mockImplementation(async (_id, _db, req) => {
      if (!req.acknowledgeWarning && req.command.startsWith('KEYS ')) {
        throw new ApiError('Confirm KEYS execution', 403, {
          error: 'BLOCKED_COMMAND',
          commandRisk: 'KEYS',
        })
      }
      if (!req.acknowledgeWarning && req.command === 'FLUSHDB') {
        throw new ApiError('Confirm FLUSHDB execution', 403, {
          error: 'BLOCKED_COMMAND',
          commandRisk: 'FLUSHDB',
        })
      }
      return {
        command: 'OK_CMD',
        executionTimeMs: 1,
        result: { type: 'status', value: 'OK' },
      }
    })

    renderCliConsole('/cli')
    const input = await screen.findByLabelText('Redis CLI Command Input')
    fireEvent.submit(input.closest('form')!)

    await user.type(input, 'hg')
    expect(screen.getByTestId('cli-autocomplete-list')).toBeInTheDocument()
    fireEvent.keyDown(input, { key: 'Tab' })
    expect(input).toHaveValue('HGET ')
    expect(screen.getByTestId('cli-syntax-hint')).toHaveTextContent('HGET key field')

    await user.clear(input)
    await user.type(input, 'pi')
    await user.click(screen.getByRole('button', { name: /Ping the Redis server/i }))
    expect(input).toHaveValue('PING ')

    await user.clear(input)
    await user.type(input, 'KEYS user:*{Enter}')
    expect(await screen.findByRole('region', { name: 'KEYS Command Warning' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Cancel' }))
    expect(screen.queryByRole('region', { name: 'KEYS Command Warning' })).not.toBeInTheDocument()

    await user.clear(input)
    await user.type(input, 'KEYS user:*{Enter}')
    await user.click(await screen.findByRole('button', { name: 'Run KEYS Anyway' }))
    expect(executeSpy).toHaveBeenCalledWith('local-redis', 0, {
      command: 'KEYS user:*',
      acknowledgeWarning: true,
    })

    await user.type(input, 'FLUSHDB{Enter}')
    expect(await screen.findByText('Confirm FLUSHDB Execution')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Cancel' }))

    await user.clear(input)
    await user.type(input, 'FLUSHDB{Enter}')
    await user.click(await screen.findByRole('button', { name: 'Flush Database' }))
    expect(executeSpy).toHaveBeenCalledWith('local-redis', 0, {
      command: 'FLUSHDB',
      acknowledgeWarning: true,
    })

    fireEvent.keyDown(input, { key: 'ArrowUp' })
    expect(input).toHaveValue('FLUSHDB')
    fireEvent.keyDown(input, { key: 'ArrowUp' })
    expect(input).toHaveValue('KEYS user:*')
    fireEvent.keyDown(input, { key: 'ArrowDown' })
    expect(input).toHaveValue('FLUSHDB')
    fireEvent.keyDown(input, { key: 'ArrowDown' })
    expect(input).toHaveValue('')
  })

  it('givenNestedLargeTreeExpensiveCommandAndDegradedCatalog_whenExecuted_thenBoundsNodesAndPromptsConfirmation', async () => {
    const user = userEvent.setup()
    const nestedChildren = Array.from({ length: 80 }, (_, idx) => ({
      type: 'string' as const,
      value: `item-${idx}`,
    }))
    const nestedArray = Array.from({ length: 10 }, () => ({
      type: 'array' as const,
      value: nestedChildren,
    }))
    const executeSpy = vi
      .spyOn(cliApi, 'executeCliCommand')
      .mockResolvedValueOnce({
        command: 'LRANGE big 0 -1',
        executionTimeMs: 4,
        result: { type: 'array', value: nestedArray },
        metadataDegraded: true,
      })
      .mockRejectedValueOnce(
        new ApiError('Command HGETALL has O(N) complexity.', 403, {
          error: 'BLOCKED_COMMAND',
          commandRisk: 'EXPENSIVE',
        }),
      )
      .mockRejectedValueOnce(
        new ApiError('Command HGETALL has O(N) complexity.', 403, {
          error: 'BLOCKED_COMMAND',
          commandRisk: 'EXPENSIVE',
        }),
      )
      .mockResolvedValueOnce({
        command: 'HGETALL user:1',
        executionTimeMs: 2,
        result: { type: 'array', value: [{ type: 'string', value: 'm1' }] },
      })

    renderCliConsole('/instances/local-redis/databases/0/cli')
    const input = await screen.findByLabelText('Redis CLI Command Input')

    await user.type(input, 'LRANGE big 0 -1{Enter}')
    expect(await screen.findByTestId('cli-degraded-metadata-notice')).toBeInTheDocument()
    expect(
      screen.getAllByText(new RegExp(`omitted at ${MAX_RENDERED_NODES}-node limit`)).length,
    ).toBeGreaterThan(0)
    expect(screen.getAllByText(/^"item-/).length).toBeLessThanOrEqual(MAX_RENDERED_NODES)

    await user.type(input, 'HGETALL user:1{Enter}')
    expect(await screen.findByText('Confirm O(N) Command Execution')).toBeInTheDocument()
    expect(screen.getByRole('dialog')).toHaveAttribute('open')
    await user.click(screen.getByRole('button', { name: 'Cancel' }))
    expect(executeSpy).toHaveBeenCalledTimes(2)

    await user.clear(input)
    await user.type(input, 'HGETALL user:1{Enter}')
    await user.click(await screen.findByRole('button', { name: 'Run Anyway' }))
    expect(executeSpy).toHaveBeenLastCalledWith('local-redis', 0, {
      command: 'HGETALL user:1',
      acknowledgeWarning: true,
    })
    expect(await screen.findByText('"m1"')).toBeInTheDocument()
    expect(MAX_TRANSCRIPT_ENTRIES).toBe(50)
  })

  it('givenTranscriptExceedsMaxEntries_whenExecuted_thenRetainsLatestBoundedWindow', async () => {
    const user = userEvent.setup()
    vi.spyOn(cliApi, 'executeCliCommand').mockImplementation(async (_id, _db, req) => ({
      command: req.command,
      executionTimeMs: 1,
      result: { type: 'status', value: 'OK' },
    }))

    renderCliConsole('/instances/local-redis/databases/0/cli')
    const input = await screen.findByLabelText('Redis CLI Command Input')

    const totalCommands = MAX_TRANSCRIPT_ENTRIES + 2
    for (let idx = 1; idx <= totalCommands; idx += 1) {
      await user.type(input, `PING ${idx}{Enter}`)
    }

    const entries = await screen.findAllByTestId('cli-transcript-entry')
    expect(entries).toHaveLength(MAX_TRANSCRIPT_ENTRIES)
    expect(screen.queryByText('PING 1')).not.toBeInTheDocument()
    expect(screen.getByText(`PING ${totalCommands}`)).toBeInTheDocument()
  })
})

describe('CliConsoleView CLI config gating', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    vi.spyOn(instancesApi, 'fetchInstances').mockResolvedValue([])
  })

  it('givenConfigPending_whenRendered_thenDisplaysLoadingState', () => {
    vi.spyOn(configApi, 'fetchSystemConfig').mockReturnValue(new Promise(() => {}))

    renderCliConsole('/cli')

    expect(screen.getByText('Loading CLI configuration…')).toBeInTheDocument()
  })

  it('givenCliDisabledInConfig_whenRendered_thenDisplaysDisabledNoticeAndInstancesLink', async () => {
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 0 })
    vi.spyOn(configApi, 'fetchSystemConfig').mockResolvedValue({ cliEnabled: false, version: '0.1.1' })

    renderCliConsole('/cli')

    expect(await screen.findByText('CLI Console Disabled')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Go to Instances' })).toHaveAttribute('href', '/instances')
    expect(screen.queryByLabelText('Redis CLI Command Input')).not.toBeInTheDocument()
  })

  it('givenConfigRequestFails_whenRendered_thenDisplaysErrorAlertAndRetriesOnClick', async () => {
    const user = userEvent.setup()
    const configSpy = vi
      .spyOn(configApi, 'fetchSystemConfig')
      .mockRejectedValueOnce(new Error('Config unavailable'))
      .mockResolvedValueOnce({ cliEnabled: true, version: '0.1.1' })

    renderCliConsole('/cli')

    expect(await screen.findByRole('alert')).toHaveTextContent('Failed to load CLI configuration.')
    expect(screen.queryByLabelText('Redis CLI Command Input')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Retry' }))

    expect(configSpy).toHaveBeenCalledTimes(2)
    expect(await screen.findByText('No Redis Instance Selected')).toBeInTheDocument()
  })

  it('givenInstancesPendingAfterConfigLoads_whenRendered_thenRendersCliInputWithFallbackInstanceLabel', async () => {
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 0 })
    vi.spyOn(configApi, 'fetchSystemConfig').mockResolvedValue({ cliEnabled: true, version: '0.1.1' })
    vi.spyOn(instancesApi, 'fetchInstances').mockReturnValue(new Promise(() => {}))

    renderCliConsole('/cli')

    expect(await screen.findByLabelText('Redis CLI Command Input')).toBeInTheDocument()
  })

  it('givenBlockedTranscriptEntryWithoutErrorCode_whenRendered_thenFallsBackToErrorBadge', () => {
    render(
      <CliTranscript
        entries={[
          {
            id: 'e1',
            promptLabel: '127.0.0.1:6379[db0]',
            command: 'FLUSHALL',
            blockedMessage: 'Blocked',
          },
        ]}
        promptLabel="127.0.0.1:6379[db0]"
        isReadOnly={false}
        onSelectExample={vi.fn()}
      />,
    )

    expect(screen.getByRole('alert')).toHaveTextContent('[ERROR] Blocked')
  })

  it('givenOversizeBulkStringInTranscript_whenRendered_thenTruncatesRenderedChars', () => {
    const longValue = 'x'.repeat(MAX_RENDERED_STRING_CHARS + 25)
    render(
      <CliTranscript
        entries={[
          {
            id: 'e-long',
            promptLabel: '127.0.0.1:6379[db0]',
            command: 'GET huge',
            result: { type: 'string', value: longValue },
          },
        ]}
        promptLabel="127.0.0.1:6379[db0]"
        isReadOnly={false}
        onSelectExample={vi.fn()}
      />,
    )

    expect(screen.getByText(/\.\.\. \(25 more chars truncated\)/)).toBeInTheDocument()
  })
})
