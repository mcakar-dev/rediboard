import { apiGet, type ApiRequestOptions } from './client'
import type { RedisInfoResponse } from './types'

const DEFAULT_INFO_SECTION = 'all'

export interface WebSocketLocationOrigin {
  protocol: string
  host: string
}

export function fetchInstanceInfo(
  instanceId: string,
  section: string = DEFAULT_INFO_SECTION,
  options?: ApiRequestOptions,
): Promise<RedisInfoResponse> {
  const encodedInstanceId = encodeURIComponent(instanceId)
  const query = new URLSearchParams({ section })
  return apiGet<RedisInfoResponse>(`/instances/${encodedInstanceId}/info?${query.toString()}`, options)
}

export function buildMetricsWebSocketUrl(
  instanceId: string,
  locationOrigin: WebSocketLocationOrigin = window.location,
): string {
  const wsProtocol = locationOrigin.protocol === 'https:' ? 'wss:' : 'ws:'
  const encodedInstanceId = encodeURIComponent(instanceId)
  return `${wsProtocol}//${locationOrigin.host}/ws/instances/${encodedInstanceId}/metrics`
}
