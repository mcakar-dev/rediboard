import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api/client'
import {
  appendCliHistory,
  extractCommandRisk,
  extractErrorCode,
  extractFirstToken,
  filterCommandSuggestions,
  findCommandSpec,
  isReadOnlyCatalogCommand,
  loadCliHistory,
} from './cliCatalog'

describe('cliCatalog', () => {
  beforeEach(() => {
    window.sessionStorage.clear()
  })

  it('givenRawCommandsAndApiErrors_whenExtracted_thenNormalizesTokensErrorsAndRisks', () => {
    expect(extractFirstToken('   ')).toBe('')
    expect(extractFirstToken('  "keys" user:*')).toBe('KEYS')
    expect(extractFirstToken("'flushdb' ASYNC")).toBe('FLUSHDB')
    expect(extractFirstToken('ping')).toBe('PING')

    expect(
      extractCommandRisk(new ApiError('warn', 403, { error: 'BLOCKED_COMMAND', commandRisk: 'KEYS' })),
    ).toBe('KEYS')
    expect(
      extractCommandRisk(
        new ApiError('warn', 403, { error: 'BLOCKED_COMMAND', commandRisk: 'EXPENSIVE' }),
      ),
    ).toBe('EXPENSIVE')
    expect(
      extractCommandRisk(new ApiError('warn', 403, { error: 'BLOCKED_COMMAND', commandRisk: 'FLUSHDB' })),
    ).toBe('FLUSHDB')
    expect(
      extractCommandRisk(new ApiError('blocked', 403, { error: 'BLOCKED_COMMAND', commandRisk: 'UNKNOWN' })),
    ).toBeNull()
    expect(extractCommandRisk(new ApiError('blocked', 403, null))).toBeNull()
    expect(extractCommandRisk(new Error('network'))).toBeNull()

    expect(extractErrorCode(new ApiError('blocked', 403, { error: 'BLOCKED_COMMAND' }))).toBe(
      'BLOCKED_COMMAND',
    )
    expect(extractErrorCode(new ApiError('err', 500, {}))).toBe('EXECUTION_FAILED')
    expect(extractErrorCode(new Error('boom'))).toBe('EXECUTION_FAILED')
  })

  it('givenPartialAndCompleteInput_whenFilteringSuggestionsAndFindingSpec_thenReturnsMatchingSpecs', () => {
    expect(filterCommandSuggestions('   ')).toEqual([])
    expect(filterCommandSuggestions('GET mykey')).toEqual([])
    const hgSuggestions = filterCommandSuggestions('hg')
    expect(hgSuggestions.map((s) => s.name)).toEqual(['HGET', 'HGETALL'])

    expect(findCommandSpec('')).toBeNull()
    expect(findCommandSpec('UNKNOWN_CMD')).toBeNull()
    expect(findCommandSpec('hset user:1 name Alice')?.name).toBe('HSET')

    expect(isReadOnlyCatalogCommand('GET mykey')).toBe(true)
    expect(isReadOnlyCatalogCommand('PING')).toBe(true)
    expect(isReadOnlyCatalogCommand('SET mykey val')).toBe(false)
    expect(isReadOnlyCatalogCommand('UNKNOWN_CMD')).toBe(false)
  })

  it('givenSessionHistoryOperations_whenLoadedAndAppended_thenDeduplicatesAndHandlesStorageErrors', () => {
    expect(loadCliHistory(null, 0)).toEqual([])
    expect(loadCliHistory('local-redis', 0)).toEqual([])

    window.sessionStorage.setItem('rediboard:cli-history:local-redis:0', '{"not":"an-array"}')
    expect(loadCliHistory('local-redis', 0)).toEqual([])

    window.sessionStorage.setItem('rediboard:cli-history:local-redis:0', 'invalid-json')
    expect(loadCliHistory('local-redis', 0)).toEqual([])

    const unchanged = appendCliHistory('local-redis', 0, ['PING'], '   ')
    expect(unchanged).toEqual(['PING'])

    const deduped = appendCliHistory('local-redis', 0, ['PING'], 'PING')
    expect(deduped).toEqual(['PING'])

    const updated = appendCliHistory('local-redis', 0, ['PING'], 'DBSIZE')
    expect(updated).toEqual(['DBSIZE', 'PING'])
    expect(loadCliHistory('local-redis', 0)).toEqual(['DBSIZE', 'PING'])

    const noInstanceUpdated = appendCliHistory(null, 0, ['PING'], 'INFO')
    expect(noInstanceUpdated).toEqual(['INFO', 'PING'])

    vi.spyOn(Storage.prototype, 'setItem').mockImplementationOnce(() => {
      throw new Error('QuotaExceededError')
    })
    expect(appendCliHistory('local-redis', 0, ['PING'], 'SCAN 0')).toEqual(['SCAN 0', 'PING'])
  })
})
