import { describe, expect, it, vi } from 'vitest'
import type { KeySummary } from '@/api/types'
import { formatKeysAsCsv, formatKeysAsJson, triggerFileDownload } from './keyExport'

describe('keyExport', () => {
  const sampleKeys: KeySummary[] = [
    { key: 'user:1', type: 'string', ttl: -1 },
    { key: 'weird,"key"\nname', type: 'hash', ttl: 3600 },
    { key: '=HYPERLINK("http://evil.example")', type: 'string', ttl: 60 },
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
      count: 3,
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
      'key,type,ttl\nuser:1,string,-1\n"weird,""key""\nname",hash,3600\n"\'=HYPERLINK(""http://evil.example"")",string,60',
    )
  })

  it('givenContentAndFilename_whenTriggerFileDownload_thenCreatesAndCleansUpObjectUrlAnchor', () => {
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
    expect(revokeObjectUrlSpy).toHaveBeenCalledWith('blob:mock-url')

    clickSpy.mockRestore()
    vi.unstubAllGlobals()
  })
})
