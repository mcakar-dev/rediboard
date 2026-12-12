import { describe, expect, it } from 'vitest'
import { formatBytes, formatTtl } from './formatters'

describe('formatters', () => {
  it('givenTtlValues_whenFormatTtl_thenReturnsReadableString', () => {
    expect(formatTtl(-1)).toBe('No Limit')
    expect(formatTtl(-2)).toBe('Expired')
    expect(formatTtl(0)).toBe('0s')
    expect(formatTtl(3600)).toBe('3600s')
  })

  it('givenByteCounts_whenFormatBytes_thenReturnsReadableUnitString', () => {
    expect(formatBytes(512)).toBe('512 B')
    expect(formatBytes(2048)).toBe('2.0 KB')
    expect(formatBytes(1_572_864)).toBe('1.50 MB')
  })
})
