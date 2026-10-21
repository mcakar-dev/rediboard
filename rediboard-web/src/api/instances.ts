import { apiGet, apiPost, type ApiRequestOptions } from './client'
import type { ConnectionTestResponse, InstanceSummary } from './types'

export function fetchInstances(options?: ApiRequestOptions): Promise<InstanceSummary[]> {
  return apiGet<InstanceSummary[]>('/instances', options)
}

export function testInstanceConnection(
  instanceId: string,
  options?: ApiRequestOptions,
): Promise<ConnectionTestResponse> {
  return apiPost<ConnectionTestResponse>(`/instances/${encodeURIComponent(instanceId)}/test`, options)
}
