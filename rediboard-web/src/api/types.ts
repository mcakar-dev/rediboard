export type ConnectionStatus = 'CONNECTED' | 'DISCONNECTED' | 'ERROR'
export type RedisMode = 'STANDALONE' | 'CLUSTER' | 'SENTINEL'
export type RedisDataType = 'string' | 'hash' | 'list' | 'set' | 'zset' | 'stream'

export interface InstanceSummary {
  id: string
  name: string
  host: string
  port: number
  status: ConnectionStatus
  mode: RedisMode
  readOnly: boolean
}

export interface ConnectionTestResponse {
  success: boolean
  latencyMs: number
  version: string
  mode: RedisMode
  databases: number
}

export interface KeySummary {
  key: string
  type: string
  ttl: number
}

export interface KeyScanResponse {
  cursor: string
  hasMore: boolean
  totalEstimate: number
  keys: KeySummary[]
}

export interface KeyScanParams {
  instanceId: string
  database: number
  pattern?: string
  type?: RedisDataType
  cursor?: string
  count?: number
}

export interface StringKeyDetailResponse {
  key: string
  type: string
  ttl: number
  size: number
  memoryUsageBytes: number
  encoding: string
  valueTruncated: boolean
  value: string | null
}

export interface HashKeyDetailResponse {
  key: string
  type: 'hash'
  ttl: number
  fieldCount: number
  memoryUsageBytes: number
  cursor: string
  hasMore: boolean
  value: Record<string, string>
}

export interface SetKeyDetailResponse {
  key: string
  type: 'set'
  ttl: number
  size: number
  memoryUsageBytes: number
  cursor: string
  hasMore: boolean
  value: string[]
}

export interface GetKeyParams {
  instanceId: string
  database: number
  name: string
  force?: boolean
}

export interface CollectionKeyScanParams {
  instanceId: string
  database: number
  name: string
  cursor?: string
  count?: number
  pattern?: string
}

export interface CreateStringKeyPayload {
  key: string
  type?: 'string'
  value: string
  ttl?: number
}

export interface UpdateStringKeyPayload {
  value: string
  ttl?: number
}

export interface UpsertHashFieldPayload {
  field: string
  value: string
}

export interface AddSetMembersPayload {
  members: string[]
}

export interface CollectionMutationResponse {
  key: string
  affectedCount: number
}

export type BulkOperationType = 'DELETE' | 'SET_TTL' | 'REMOVE_TTL'

export interface BulkKeyOperationPayload {
  operation: BulkOperationType
  keys: string[]
  ttl?: number
}

export interface BulkKeyOperationResponse {
  operation: BulkOperationType
  requestedCount: number
  affectedCount: number
}
