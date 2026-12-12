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
  excludePattern?: string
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

export interface ListKeyDetailResponse {
  key: string
  type: 'list'
  ttl: number
  length: number
  memoryUsageBytes: number
  offset: number
  limit: number
  hasMore: boolean
  value: string[]
}

export interface ScoredMember {
  member: string
  score: number
}

export interface ZSetKeyDetailResponse {
  key: string
  type: 'zset'
  ttl: number
  size: number
  memoryUsageBytes: number
  cursor: string
  hasMore: boolean
  value: ScoredMember[]
}

export interface StreamEntry {
  id: string
  fields: Record<string, string>
}

export interface StreamKeyDetailResponse {
  key: string
  type: 'stream'
  ttl: number
  length: number
  memoryUsageBytes: number
  start: string
  end: string
  nextId: string | null
  hasMore: boolean
  value: StreamEntry[]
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

export interface ListKeyPageParams {
  instanceId: string
  database: number
  name: string
  offset?: number
  limit?: number
}

export interface StreamKeyPageParams {
  instanceId: string
  database: number
  name: string
  start?: string
  end?: string
  count?: number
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

export type ListPushPosition = 'HEAD' | 'TAIL'

export interface PushListElementsPayload {
  position: ListPushPosition
  values: string[]
}

export interface UpdateListElementPayload {
  index: number
  value: string
}

export interface UpsertZSetMemberPayload {
  member: string
  score: number
}

export interface CreateStreamEntryPayload {
  id?: string
  fields: Record<string, string>
}

export interface StreamEntryCreatedResponse {
  key: string
  entryId: string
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

export interface KeyspaceDatabaseStats {
  keys: number
  expires: number
  avgTtl: number
}

export interface RedisInfoResponse {
  instanceId: string
  timestamp: string
  version: string
  mode: string
  os: string
  uptimeSeconds: number
  connectedClients: number
  usedMemory: number
  usedMemoryHuman: string
  usedMemoryPeak: number
  maxMemory: number
  maxMemoryHuman: string
  maxMemoryPolicy: string
  opsPerSec: number
  keyspaceHits: number
  keyspaceMisses: number
  hitRate: number
  totalKeys: number
  keyspace: Record<string, KeyspaceDatabaseStats>
  sections: Record<string, Record<string, string>>
}

export interface MetricsSnapshot {
  timestamp: string
  uptimeSeconds: number
  connectedClients: number
  usedMemory: number
  usedMemoryHuman: string
  opsPerSec: number
  hitRate: number
  totalKeys: number
  keyspace: Record<string, KeyspaceDatabaseStats>
}

export interface SavedView {
  id: string
  name: string
  instanceId: string
  database: number
  pattern: string
  excludePattern: string | null
  type: RedisDataType | null
  columns: string[]
}

export interface CreateSavedViewPayload {
  name: string
  instanceId: string
  database: number
  pattern?: string
  excludePattern?: string | null
  type?: RedisDataType | null
  columns?: string[]
}

export type CliResultType = 'string' | 'integer' | 'double' | 'status' | 'nil' | 'error' | 'array'

export interface CliResultValue {
  type: CliResultType
  value: string | number | CliResultValue[] | null
}

export interface CliCommandRequest {
  command: string
  acknowledgeWarning?: boolean
}

export interface CliCommandResponse {
  command: string
  executionTimeMs: number
  result: CliResultValue
  metadataDegraded?: boolean
}


export interface SystemConfig {
  cliEnabled: boolean
  version: string
}
