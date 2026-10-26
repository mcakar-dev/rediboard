import { apiDelete, apiGet, apiPost, apiPut, type ApiRequestOptions } from './client'
import type {
  BulkKeyOperationPayload,
  BulkKeyOperationResponse,
  CreateStringKeyPayload,
  GetKeyParams,
  KeyScanParams,
  KeyScanResponse,
  StringKeyDetailResponse,
  UpdateStringKeyPayload,
} from './types'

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

export function fetchStringKeyDetail(
  params: GetKeyParams,
  options?: ApiRequestOptions,
): Promise<StringKeyDetailResponse> {
  const searchParams = new URLSearchParams()
  searchParams.set('name', params.name)
  if (params.force) {
    searchParams.set('force', 'true')
  }
  const encodedInstanceId = encodeURIComponent(params.instanceId)
  return apiGet<StringKeyDetailResponse>(
    `/instances/${encodedInstanceId}/databases/${params.database}/key?${searchParams.toString()}`,
    options,
  )
}

export function createStringKey(
  instanceId: string,
  database: number,
  payload: CreateStringKeyPayload,
  options?: ApiRequestOptions,
): Promise<StringKeyDetailResponse> {
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiPost<StringKeyDetailResponse>(
    `/instances/${encodedInstanceId}/databases/${database}/keys`,
    { ...options, body: { ...payload, type: payload.type ?? 'string' } },
  )
}

export function updateStringKey(
  instanceId: string,
  database: number,
  name: string,
  payload: UpdateStringKeyPayload,
  options?: ApiRequestOptions,
): Promise<StringKeyDetailResponse> {
  const searchParams = new URLSearchParams({ name })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiPut<StringKeyDetailResponse>(
    `/instances/${encodedInstanceId}/databases/${database}/key?${searchParams.toString()}`,
    { ...options, body: payload },
  )
}

export function deleteSingleKey(
  instanceId: string,
  database: number,
  name: string,
  options?: ApiRequestOptions,
): Promise<void> {
  const searchParams = new URLSearchParams({ name })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiDelete(
    `/instances/${encodedInstanceId}/databases/${database}/key?${searchParams.toString()}`,
    options,
  )
}

export function executeBulkKeyOperation(
  instanceId: string,
  database: number,
  payload: BulkKeyOperationPayload,
  options?: ApiRequestOptions,
): Promise<BulkKeyOperationResponse> {
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiPost<BulkKeyOperationResponse>(
    `/instances/${encodedInstanceId}/databases/${database}/keys/bulk`,
    { ...options, body: payload },
  )
}
