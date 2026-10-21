export type ConnectionStatus = 'CONNECTED' | 'DISCONNECTED' | 'ERROR'
export type RedisMode = 'STANDALONE' | 'CLUSTER' | 'SENTINEL'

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
