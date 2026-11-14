import { describe, expect, it, vi } from 'vitest'
import * as client from './client'
import { executeCliCommand } from './cli'

describe('cli API', () => {
  it('givenCliCommandPayload_whenExecuteCliCommand_thenPostsToEncodedInstanceDatabaseCliEndpoint', async () => {
    const apiPostSpy = vi.spyOn(client, 'apiPost').mockResolvedValueOnce({
      command: 'PING',
      executionTimeMs: 1,
      result: { type: 'status', value: 'PONG' },
    })

    const result = await executeCliCommand('local/redis', 2, {
      command: 'PING',
      acknowledgeWarning: false,
    })

    expect(apiPostSpy).toHaveBeenCalledWith('/instances/local%2Fredis/databases/2/cli', {
      body: { command: 'PING', acknowledgeWarning: false },
    })
    expect(result).toEqual({
      command: 'PING',
      executionTimeMs: 1,
      result: { type: 'status', value: 'PONG' },
    })
  })
})
