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
