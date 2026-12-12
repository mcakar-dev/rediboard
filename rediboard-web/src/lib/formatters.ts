const BYTES_PER_KB = 1024
const BYTES_PER_MB = 1024 * 1024

export function formatTtl(ttl: number): string {
  if (ttl === -1) {
    return 'No Limit'
  }
  if (ttl < 0) {
    return 'Expired'
  }
  return `${ttl}s`
}

export function formatBytes(bytes: number): string {
  if (bytes < BYTES_PER_KB) {
    return `${bytes} B`
  }
  if (bytes < BYTES_PER_MB) {
    return `${(bytes / BYTES_PER_KB).toFixed(1)} KB`
  }
  return `${(bytes / BYTES_PER_MB).toFixed(2)} MB`
}
