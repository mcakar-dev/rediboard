import { apiGet, type ApiRequestOptions } from './client'
import type { SystemConfig } from './types'

export function fetchSystemConfig(options?: ApiRequestOptions): Promise<SystemConfig> {
  return apiGet<SystemConfig>('/config', options)
}
