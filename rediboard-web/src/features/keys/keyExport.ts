import type { KeySummary, RedisDataType } from '@/api/types'

export interface KeyExportMetadata {
  instanceId: string
  database: number
  pattern: string
  excludePattern?: string
  type?: RedisDataType
}

const CSV_HEADER = 'key,type,ttl'
const FORMULA_PREFIX_REGEX = /^[=+\-@\t\r]/

function escapeCsvCell(value: string): string {
  const neutralized = FORMULA_PREFIX_REGEX.test(value) ? `'${value}` : value
  if (
    neutralized.includes('"') ||
    neutralized.includes(',') ||
    neutralized.includes('\n') ||
    neutralized.includes('\r')
  ) {
    return `"${neutralized.replace(/"/g, '""')}"`
  }
  return neutralized
}

export function formatKeysAsJson(keys: KeySummary[], metadata: KeyExportMetadata): string {
  return JSON.stringify(
    {
      instanceId: metadata.instanceId,
      database: metadata.database,
      pattern: metadata.pattern,
      excludePattern: metadata.excludePattern ?? null,
      type: metadata.type ?? null,
      count: keys.length,
      keys,
    },
    null,
    2,
  )
}

export function formatKeysAsCsv(keys: KeySummary[]): string {
  const rows = keys.map(
    (item) =>
      `${escapeCsvCell(item.key)},${escapeCsvCell(item.type)},${String(item.ttl)}`,
  )
  return [CSV_HEADER, ...rows].join('\n')
}

export function triggerFileDownload(content: string, filename: string, mimeType: string): void {
  const blob = new Blob([content], { type: mimeType })
  const objectUrl = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = objectUrl
  anchor.download = filename
  document.body.appendChild(anchor)
  anchor.click()
  document.body.removeChild(anchor)
  URL.revokeObjectURL(objectUrl)
}
