import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api/client'
import * as cliApi from '@/api/cli'
import * as instancesApi from '@/api/instances'
import { useInstanceStore } from '@/stores/instanceStore'
import { CliConsoleView } from './CliConsoleView'
import { MAX_RENDERED_ARRAY_ITEMS } from './CliTranscript'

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
    vi.restoreAllMocks()
    vi.spyOn(instancesApi, 'fetchInstances').mockResolvedValue(MOCK_INSTANCES)
  })

  it('givenNoActiveInstance_whenRendered_thenDisplaysEmptyInstanceSelectionPrompt', () => {
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })

    renderCliConsole('/cli')

    expect(screen.getByText('No Redis Instance Selected')).toBeInTheDocument()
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
          status: 403,
          code: 'DANGEROUS_COMMAND_BLOCKED',
          message: 'Command FLUSHALL is blocked for safety.',
          timestamp: '2026-11-15T00:00:00Z',
        }),
      )
      .mockRejectedValueOnce(new Error(''))
      .mockRejectedValueOnce('NonErrorRejection')

    renderCliConsole('/cli')

    const input = screen.getByLabelText('Redis CLI Command Input')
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
    expect(screen.getByText('[DANGEROUS_COMMAND_BLOCKED]')).toBeInTheDocument()
    expect(screen.getAllByText('Command execution failed')).toHaveLength(2)

    await user.click(screen.getByRole('button', { name: 'Clear Console' }))
    expect(screen.getByTestId('cli-empty-state')).toBeInTheDocument()
  })

  it('givenAutocompleteHistoryAndRiskGates_whenInteracted_thenHandlesKeysWarningFlushDbModalAndHistoryNavigation', async () => {
    const user = userEvent.setup()
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 0 })

    const executeSpy = vi.spyOn(cliApi, 'executeCliCommand').mockResolvedValue({
      command: 'OK_CMD',
      executionTimeMs: 1,
      result: { type: 'status', value: 'OK' },
    })

    renderCliConsole('/cli')
    const input = screen.getByLabelText('Redis CLI Command Input')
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
    expect(screen.getByRole('region', { name: 'KEYS Command Warning' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Cancel' }))
    expect(screen.queryByRole('region', { name: 'KEYS Command Warning' })).not.toBeInTheDocument()

    await user.clear(input)
    await user.type(input, 'KEYS user:*{Enter}')
    await user.click(screen.getByRole('button', { name: 'Run KEYS Anyway' }))
    expect(executeSpy).toHaveBeenCalledWith('local-redis', 0, {
      command: 'KEYS user:*',
      acknowledgeWarning: true,
    })

    await user.type(input, 'FLUSHDB{Enter}')
    expect(screen.getByText('Confirm FLUSHDB Execution')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Cancel' }))

    await user.clear(input)
    await user.type(input, 'FLUSHDB{Enter}')
    await user.click(screen.getByRole('button', { name: 'Flush Database' }))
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
})
