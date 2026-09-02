import { apiGet } from './client'
import type { InstanceSummary } from './types'

export function fetchInstances(): Promise<InstanceSummary[]> {
  return apiGet<InstanceSummary[]>('/instances')
}
