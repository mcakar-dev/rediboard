import { describe, expect, it, vi } from 'vitest'
import type { KeySummary } from '@/api/types'
import { formatKeysAsCsv, formatKeysAsJson, prepareKeyExport, triggerFileDownload } from './keyExport'

describe('keyExport', () => {
  const sampleKeys: KeySummary[] = [
    { key: 'user:1', type: 'string', ttl: -1 },
    { key: 'weird,"key"\nname', type: 'hash', ttl: 3600 },
    { key: '=HYPERLINK("http://evil.example")', type: 'string', ttl: 60 },
    { key: '  =CMD()', type: 'string', ttl: 60 },
    { key: '|calc', type: 'string', ttl: 60 },
  ]

  it('givenKeysAndMetadata_whenFormatKeysAsJson_thenSerializesMetadataAndKeys', () => {
    const json = formatKeysAsJson(sampleKeys, {
      instanceId: 'local-redis',
      database: 0,
      pattern: 'user:*',
      excludePattern: '*:temp',
      type: 'string',
    })
    const parsed = JSON.parse(json) as Record<string, unknown>

    expect(parsed).toEqual({
      instanceId: 'local-redis',
      database: 0,
      pattern: 'user:*',
      excludePattern: '*:temp',
      type: 'string',
      count: 5,
      keys: sampleKeys,
    })

    const jsonDefaults = JSON.parse(
      formatKeysAsJson(sampleKeys, {
        instanceId: 'local-redis',
        database: 0,
        pattern: '*',
      }),
    ) as Record<string, unknown>
    expect(jsonDefaults.excludePattern).toBeNull()
    expect(jsonDefaults.type).toBeNull()
  })

  it('givenKeysWithSpecialCharactersAndFormulaPrefixes_whenFormatKeysAsCsv_thenNeutralizesFormulasAndEscapesCells', () => {
    const csv = formatKeysAsCsv(sampleKeys)

    expect(csv).toBe(
      'key,type,ttl\nuser:1,string,-1\n"weird,""key""\nname",hash,3600\n"\'=HYPERLINK(""http://evil.example"")",string,60\n\'  =CMD(),string,60\n\'|calc,string,60',
    )
  })

  it('givenUnsafeInstanceId_whenPrepareKeyExport_thenSanitizesDownloadFilename', () => {
    const prepared = prepareKeyExport(sampleKeys, new Set(['user:1']), 'csv', {
      instanceId: '../prod/redis:1',
      database: 2,
      pattern: '*',
    })

    expect(prepared.filename).toBe('prod_redis_1-db2-keys.csv')
    expect(prepared.count).toBe(1)

    const fallbackPrepared = prepareKeyExport(sampleKeys, new Set(), 'json', {
      instanceId: '///',
      database: 2,
      pattern: '*',
    })

    expect(fallbackPrepared.filename).toBe('instance-db2-keys.json')
    expect(fallbackPrepared.count).toBe(5)
  })

  it('givenContentAndFilename_whenTriggerFileDownload_thenCreatesAndCleansUpObjectUrlAnchorAfterDelay', () => {
    vi.useFakeTimers()
    const createObjectUrlSpy = vi.fn().mockReturnValue('blob:mock-url')
    const revokeObjectUrlSpy = vi.fn()
    vi.stubGlobal('URL', {
      ...URL,
      createObjectURL: createObjectUrlSpy,
      revokeObjectURL: revokeObjectUrlSpy,
    })
    const clickSpy = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {})

    triggerFileDownload('key,type,ttl', 'export.csv', 'text/csv')

    expect(createObjectUrlSpy).toHaveBeenCalledTimes(1)
    expect(clickSpy).toHaveBeenCalledTimes(1)
    expect(revokeObjectUrlSpy).not.toHaveBeenCalled()

    vi.advanceTimersByTime(1000)
    expect(revokeObjectUrlSpy).toHaveBeenCalledWith('blob:mock-url')

    clickSpy.mockRestore()
    vi.unstubAllGlobals()
    vi.useRealTimers()
  })
})
