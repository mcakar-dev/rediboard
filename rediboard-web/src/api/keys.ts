import { apiDelete, apiGet, apiPost, apiPut, type ApiRequestOptions } from './client'
import type {
  AddSetMembersPayload,
  BulkKeyOperationPayload,
  BulkKeyOperationResponse,
  CollectionKeyScanParams,
  CollectionMutationResponse,
  CreateStringKeyPayload,
  GetKeyParams,
  HashKeyDetailResponse,
  KeyScanParams,
  KeyScanResponse,
  SetKeyDetailResponse,
  StringKeyDetailResponse,
  UpdateStringKeyPayload,
  UpsertHashFieldPayload,
} from './types'

export const DEFAULT_SCAN_PATTERN = '*'
export const INITIAL_SCAN_CURSOR = '0'
export const DEFAULT_SCAN_COUNT = 100

function buildCollectionDetailUrl(params: CollectionKeyScanParams): string {
  const searchParams = new URLSearchParams()
  searchParams.set('name', params.name)
  searchParams.set('cursor', params.cursor ?? INITIAL_SCAN_CURSOR)
  searchParams.set('count', String(params.count ?? DEFAULT_SCAN_COUNT))
  searchParams.set('pattern', params.pattern ?? DEFAULT_SCAN_PATTERN)
  const encodedInstanceId = encodeURIComponent(params.instanceId)
  return `/instances/${encodedInstanceId}/databases/${params.database}/key?${searchParams.toString()}`
}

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

export function fetchHashKeyDetail(
  params: CollectionKeyScanParams,
  options?: ApiRequestOptions,
): Promise<HashKeyDetailResponse> {
  return apiGet<HashKeyDetailResponse>(buildCollectionDetailUrl(params), options)
}

export function fetchSetKeyDetail(
  params: CollectionKeyScanParams,
  options?: ApiRequestOptions,
): Promise<SetKeyDetailResponse> {
  return apiGet<SetKeyDetailResponse>(buildCollectionDetailUrl(params), options)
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

export function upsertHashField(
  instanceId: string,
  database: number,
  name: string,
  payload: UpsertHashFieldPayload,
  options?: ApiRequestOptions,
): Promise<CollectionMutationResponse> {
  const searchParams = new URLSearchParams({ name })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiPut<CollectionMutationResponse>(
    `/instances/${encodedInstanceId}/databases/${database}/key/hash/fields?${searchParams.toString()}`,
    { ...options, body: payload },
  )
}

export function deleteHashField(
  instanceId: string,
  database: number,
  name: string,
  field: string,
  options?: ApiRequestOptions,
): Promise<void> {
  const searchParams = new URLSearchParams({ name, field })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiDelete(
    `/instances/${encodedInstanceId}/databases/${database}/key/hash/fields?${searchParams.toString()}`,
    options,
  )
}

export function addSetMembers(
  instanceId: string,
  database: number,
  name: string,
  payload: AddSetMembersPayload,
  options?: ApiRequestOptions,
): Promise<CollectionMutationResponse> {
  const searchParams = new URLSearchParams({ name })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiPost<CollectionMutationResponse>(
    `/instances/${encodedInstanceId}/databases/${database}/key/set/members?${searchParams.toString()}`,
    { ...options, body: payload },
  )
}

export function removeSetMember(
  instanceId: string,
  database: number,
  name: string,
  member: string,
  options?: ApiRequestOptions,
): Promise<void> {
  const searchParams = new URLSearchParams({ name, member })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiDelete(
    `/instances/${encodedInstanceId}/databases/${database}/key/set/members?${searchParams.toString()}`,
    options,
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
