import { useEffect, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { buildMetricsWebSocketUrl, fetchInstanceInfo } from '@/api/monitoring'
import type { MetricsSnapshot } from '@/api/types'

export const MAX_METRICS_HISTORY = 30
export const INITIAL_RECONNECT_DELAY_MS = 1_000
export const MAX_RECONNECT_DELAY_MS = 30_000
export const MAX_RECONNECT_ATTEMPTS = 5
export const DEFAULT_INFO_SECTION = 'all'
const EMPTY_HISTORY: MetricsSnapshot[] = []

export type MetricsStreamStatus = 'IDLE' | 'CONNECTING' | 'LIVE' | 'ERROR'

interface StreamState {
  instanceId: string | null
  status: MetricsStreamStatus
  history: MetricsSnapshot[]
}

export interface InstanceMetricsStreamResult {
  status: MetricsStreamStatus
  history: MetricsSnapshot[]
  latestSnapshot: MetricsSnapshot | null
}

export function useInstanceInfo(
  instanceId: string | null,
  section: string = DEFAULT_INFO_SECTION,
  staleTime?: number,
) {
  return useQuery({
    queryKey: ['instance-info', instanceId, section],
    queryFn: ({ signal }) => fetchInstanceInfo(instanceId as string, section, { signal }),
    enabled: Boolean(instanceId),
    staleTime,
  })
}

function isValidKeyspaceStats(entry: unknown): boolean {
  if (typeof entry !== 'object' || entry === null || Array.isArray(entry)) {
    return false
  }
  const stats = entry as Record<string, unknown>
  return (
    typeof stats.keys === 'number' &&
    typeof stats.expires === 'number' &&
    typeof stats.avgTtl === 'number'
  )
}

function isValidMetricsSnapshot(value: unknown): value is MetricsSnapshot {
  if (typeof value !== 'object' || value === null) {
    return false
  }
  const candidate = value as Record<string, unknown>
  if (
    typeof candidate.timestamp !== 'string' ||
    typeof candidate.uptimeSeconds !== 'number' ||
    typeof candidate.usedMemory !== 'number' ||
    typeof candidate.usedMemoryHuman !== 'string' ||
    typeof candidate.opsPerSec !== 'number' ||
    typeof candidate.connectedClients !== 'number' ||
    typeof candidate.hitRate !== 'number' ||
    typeof candidate.totalKeys !== 'number' ||
    typeof candidate.keyspace !== 'object' ||
    candidate.keyspace === null ||
    Array.isArray(candidate.keyspace)
  ) {
    return false
  }
  return Object.values(candidate.keyspace as Record<string, unknown>).every(isValidKeyspaceStats)
}

function getHistoryForInstance(previous: StreamState, instanceId: string): MetricsSnapshot[] {
  return previous.instanceId === instanceId ? previous.history : EMPTY_HISTORY
}

export function useInstanceMetricsStream(instanceId: string | null): InstanceMetricsStreamResult {
  const [streamState, setStreamState] = useState<StreamState>({
    instanceId: null,
    status: 'IDLE',
    history: EMPTY_HISTORY,
  })

  useEffect(() => {
    if (!instanceId) {
      return undefined
    }

    let closedByCleanup = false
    let reconnectAttempt = 0
    let reconnectTimer: number | null = null
    let activeSocket: WebSocket | null = null

    const clearReconnectTimer = () => {
      if (reconnectTimer !== null) {
        globalThis.clearTimeout(reconnectTimer)
        reconnectTimer = null
      }
    }

    const scheduleReconnectOnFailure = (socket?: WebSocket) => {
      if (closedByCleanup || (socket !== undefined && activeSocket !== socket)) {
        return
      }
      setStreamState((previous) => ({
        instanceId,
        status: 'ERROR',
        history: getHistoryForInstance(previous, instanceId),
      }))
      if (reconnectTimer === null && reconnectAttempt < MAX_RECONNECT_ATTEMPTS) {
        const delay = Math.min(
          INITIAL_RECONNECT_DELAY_MS * 2 ** reconnectAttempt,
          MAX_RECONNECT_DELAY_MS,
        )
        reconnectAttempt += 1
        reconnectTimer = globalThis.setTimeout(() => {
          reconnectTimer = null
          connect()
        }, delay)
      }
    }

    const connect = () => {
      const previousSocket = activeSocket
      activeSocket = null
      previousSocket?.close()

      let socket: WebSocket
      try {
        socket = new WebSocket(buildMetricsWebSocketUrl(instanceId))
      } catch {
        scheduleReconnectOnFailure()
        return
      }
      activeSocket = socket

      socket.onopen = () => {
        if (closedByCleanup || activeSocket !== socket) {
          return
        }
        reconnectAttempt = 0
        clearReconnectTimer()
        setStreamState((previous) => ({
          instanceId,
          status: 'LIVE',
          history: getHistoryForInstance(previous, instanceId),
        }))
      }

      socket.onmessage = (event: MessageEvent) => {
        if (closedByCleanup || activeSocket !== socket || typeof event.data !== 'string') {
          return
        }
        try {
          const parsed: unknown = JSON.parse(event.data)
          if (!isValidMetricsSnapshot(parsed)) {
            return
          }
          setStreamState((previous) => {
            const baseHistory = getHistoryForInstance(previous, instanceId)
            const nextHistory = [...baseHistory, parsed].slice(-MAX_METRICS_HISTORY)
            return {
              instanceId,
              status: 'LIVE',
              history: nextHistory,
            }
          })
        } catch {
          return
        }
      }

      const handleDisconnect = () => scheduleReconnectOnFailure(socket)
      socket.onerror = handleDisconnect
      socket.onclose = handleDisconnect
    }

    connect()

    return () => {
      closedByCleanup = true
      clearReconnectTimer()
      activeSocket?.close()
    }
  }, [instanceId])

  if (!instanceId) {
    return {
      status: 'IDLE',
      history: EMPTY_HISTORY,
      latestSnapshot: null,
    }
  }

  const isCurrentInstance = streamState.instanceId === instanceId
  const activeHistory = isCurrentInstance ? streamState.history : EMPTY_HISTORY
  const activeStatus: MetricsStreamStatus = isCurrentInstance ? streamState.status : 'CONNECTING'
  const latestSnapshot =
    activeHistory.length > 0 ? activeHistory[activeHistory.length - 1] : null

  return {
    status: activeStatus,
    history: activeHistory,
    latestSnapshot,
  }
}
