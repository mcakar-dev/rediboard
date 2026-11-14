import { apiDelete, apiGet, apiPost, apiPut, type ApiRequestOptions } from './client'
import type {
  AddSetMembersPayload,
  BulkKeyOperationPayload,
  BulkKeyOperationResponse,
  CollectionKeyScanParams,
  CollectionMutationResponse,
  CreateStreamEntryPayload,
  CreateStringKeyPayload,
  GetKeyParams,
  HashKeyDetailResponse,
  KeyScanParams,
  KeyScanResponse,
  ListKeyDetailResponse,
  ListKeyPageParams,
  PushListElementsPayload,
  SetKeyDetailResponse,
  StreamEntryCreatedResponse,
  StreamKeyDetailResponse,
  StreamKeyPageParams,
  StringKeyDetailResponse,
  UpdateListElementPayload,
  UpdateStringKeyPayload,
  UpsertHashFieldPayload,
  UpsertZSetMemberPayload,
  ZSetKeyDetailResponse,
} from './types'

export const DEFAULT_SCAN_PATTERN = '*'
export const INITIAL_SCAN_CURSOR = '0'
export const DEFAULT_SCAN_COUNT = 100
export const INITIAL_LIST_OFFSET = 0
export const DEFAULT_STREAM_START = '-'
export const DEFAULT_STREAM_END = '+'

function buildCollectionDetailUrl(params: CollectionKeyScanParams): string {
  const searchParams = new URLSearchParams()
  searchParams.set('name', params.name)
  searchParams.set('cursor', params.cursor ?? INITIAL_SCAN_CURSOR)
  searchParams.set('count', String(params.count ?? DEFAULT_SCAN_COUNT))
  searchParams.set('pattern', params.pattern ?? DEFAULT_SCAN_PATTERN)
  const encodedInstanceId = encodeURIComponent(params.instanceId)
  return `/instances/${encodedInstanceId}/databases/${params.database}/key?${searchParams.toString()}`
}

function buildListDetailUrl(params: ListKeyPageParams): string {
  const searchParams = new URLSearchParams()
  searchParams.set('name', params.name)
  searchParams.set('offset', String(params.offset ?? INITIAL_LIST_OFFSET))
  searchParams.set('limit', String(params.limit ?? DEFAULT_SCAN_COUNT))
  const encodedInstanceId = encodeURIComponent(params.instanceId)
  return `/instances/${encodedInstanceId}/databases/${params.database}/key?${searchParams.toString()}`
}

function buildStreamDetailUrl(params: StreamKeyPageParams): string {
  const searchParams = new URLSearchParams()
  searchParams.set('name', params.name)
  searchParams.set('start', params.start ?? DEFAULT_STREAM_START)
  searchParams.set('end', params.end ?? DEFAULT_STREAM_END)
  searchParams.set('count', String(params.count ?? DEFAULT_SCAN_COUNT))
  const encodedInstanceId = encodeURIComponent(params.instanceId)
  return `/instances/${encodedInstanceId}/databases/${params.database}/key?${searchParams.toString()}`
}

export function fetchKeys(
  params: KeyScanParams,
  options?: ApiRequestOptions,
): Promise<KeyScanResponse> {
  const searchParams = new URLSearchParams()
  searchParams.set('pattern', params.pattern ?? DEFAULT_SCAN_PATTERN)
  if (params.excludePattern) {
    searchParams.set('excludePattern', params.excludePattern)
  }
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

export function fetchListKeyDetail(
  params: ListKeyPageParams,
  options?: ApiRequestOptions,
): Promise<ListKeyDetailResponse> {
  return apiGet<ListKeyDetailResponse>(buildListDetailUrl(params), options)
}

export function fetchZSetKeyDetail(
  params: CollectionKeyScanParams,
  options?: ApiRequestOptions,
): Promise<ZSetKeyDetailResponse> {
  return apiGet<ZSetKeyDetailResponse>(buildCollectionDetailUrl(params), options)
}

export function fetchStreamKeyDetail(
  params: StreamKeyPageParams,
  options?: ApiRequestOptions,
): Promise<StreamKeyDetailResponse> {
  return apiGet<StreamKeyDetailResponse>(buildStreamDetailUrl(params), options)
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

export function pushListElements(
  instanceId: string,
  database: number,
  name: string,
  payload: PushListElementsPayload,
  options?: ApiRequestOptions,
): Promise<CollectionMutationResponse> {
  const searchParams = new URLSearchParams({ name })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiPost<CollectionMutationResponse>(
    `/instances/${encodedInstanceId}/databases/${database}/key/list/elements?${searchParams.toString()}`,
    { ...options, body: payload },
  )
}

export function updateListElement(
  instanceId: string,
  database: number,
  name: string,
  payload: UpdateListElementPayload,
  options?: ApiRequestOptions,
): Promise<CollectionMutationResponse> {
  const searchParams = new URLSearchParams({ name })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiPut<CollectionMutationResponse>(
    `/instances/${encodedInstanceId}/databases/${database}/key/list/elements?${searchParams.toString()}`,
    { ...options, body: payload },
  )
}

export function removeListElements(
  instanceId: string,
  database: number,
  name: string,
  value: string,
  count = 1,
  options?: ApiRequestOptions,
): Promise<void> {
  const searchParams = new URLSearchParams({ name, value, count: String(count) })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiDelete(
    `/instances/${encodedInstanceId}/databases/${database}/key/list/elements?${searchParams.toString()}`,
    options,
  )
}

export function upsertZSetMember(
  instanceId: string,
  database: number,
  name: string,
  payload: UpsertZSetMemberPayload,
  options?: ApiRequestOptions,
): Promise<CollectionMutationResponse> {
  const searchParams = new URLSearchParams({ name })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiPut<CollectionMutationResponse>(
    `/instances/${encodedInstanceId}/databases/${database}/key/zset/members?${searchParams.toString()}`,
    { ...options, body: payload },
  )
}

export function removeZSetMember(
  instanceId: string,
  database: number,
  name: string,
  member: string,
  options?: ApiRequestOptions,
): Promise<void> {
  const searchParams = new URLSearchParams({ name, member })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiDelete(
    `/instances/${encodedInstanceId}/databases/${database}/key/zset/members?${searchParams.toString()}`,
    options,
  )
}

export function addStreamEntry(
  instanceId: string,
  database: number,
  name: string,
  payload: CreateStreamEntryPayload,
  options?: ApiRequestOptions,
): Promise<StreamEntryCreatedResponse> {
  const searchParams = new URLSearchParams({ name })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiPost<StreamEntryCreatedResponse>(
    `/instances/${encodedInstanceId}/databases/${database}/key/stream/entries?${searchParams.toString()}`,
    { ...options, body: payload },
  )
}

export function deleteStreamEntry(
  instanceId: string,
  database: number,
  name: string,
  id: string,
  options?: ApiRequestOptions,
): Promise<void> {
  const searchParams = new URLSearchParams({ name, id })
  const encodedInstanceId = encodeURIComponent(instanceId)
  return apiDelete(
    `/instances/${encodedInstanceId}/databases/${database}/key/stream/entries?${searchParams.toString()}`,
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
