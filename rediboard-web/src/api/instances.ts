import { apiGet, type ApiGetOptions } from './client'
import type { InstanceSummary } from './types'

export function fetchInstances(options?: ApiGetOptions): Promise<InstanceSummary[]> {
  return apiGet<InstanceSummary[]>('/instances', options)
}
