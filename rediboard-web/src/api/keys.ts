import { apiGet, type ApiRequestOptions } from './client'
import type { KeyScanParams, KeyScanResponse } from './types'

export const DEFAULT_SCAN_PATTERN = '*'
export const INITIAL_SCAN_CURSOR = '0'
export const DEFAULT_SCAN_COUNT = 100

export function fetchKeys(
  params: KeyScanParams,
  options?: ApiRequestOptions,
): Promise<KeyScanResponse> {
  const searchParams = new URLSearchParams()
  searchParams.set('pattern', params.pattern ?? DEFAULT_SCAN_PATTERN)
  if (params.type) {
    searchParams.set('type', params.type)
  }
  searchParams.set('cursor', params.cursor ?? INITIAL_SCAN_CURSOR)
  searchParams.set('count', String(params.count ?? DEFAULT_SCAN_COUNT))

  const encodedInstanceId = encodeURIComponent(params.instanceId)
  return apiGet<KeyScanResponse>(
    `/instances/${encodedInstanceId}/databases/${params.database}/keys?${searchParams.toString()}`,
    options,
  )
}
