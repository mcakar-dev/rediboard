import { useEffect, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { buildMetricsWebSocketUrl, fetchInstanceInfo } from '@/api/monitoring'
import type { MetricsSnapshot } from '@/api/types'

export const MAX_METRICS_HISTORY = 30
const DEFAULT_INFO_SECTION = 'all'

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

export function useInstanceInfo(instanceId: string | null, section: string = DEFAULT_INFO_SECTION) {
  return useQuery({
    queryKey: ['instance-info', instanceId, section],
    queryFn: ({ signal }) => fetchInstanceInfo(instanceId as string, section, { signal }),
    enabled: Boolean(instanceId),
  })
}

function isValidMetricsSnapshot(value: unknown): value is MetricsSnapshot {
  if (typeof value !== 'object' || value === null) {
    return false
  }
  const candidate = value as Record<string, unknown>
  return (
    typeof candidate.timestamp === 'string' &&
    typeof candidate.usedMemory === 'number' &&
    typeof candidate.opsPerSec === 'number' &&
    typeof candidate.connectedClients === 'number' &&
    typeof candidate.hitRate === 'number'
  )
}

function getHistoryForInstance(previous: StreamState, instanceId: string): MetricsSnapshot[] {
  return previous.instanceId === instanceId ? previous.history : []
}

export function useInstanceMetricsStream(instanceId: string | null): InstanceMetricsStreamResult {
  const [streamState, setStreamState] = useState<StreamState>({
    instanceId: null,
    status: 'IDLE',
    history: [],
  })

  useEffect(() => {
    if (!instanceId) {
      return undefined
    }

    let closedByCleanup = false
    const socket = new WebSocket(buildMetricsWebSocketUrl(instanceId))

    socket.onopen = () => {
      if (!closedByCleanup) {
        setStreamState((previous) => ({
          instanceId,
          status: 'LIVE',
          history: getHistoryForInstance(previous, instanceId),
        }))
      }
    }

    socket.onmessage = (event: MessageEvent) => {
      if (closedByCleanup || typeof event.data !== 'string') {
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

    const handleDisconnect = () => {
      if (!closedByCleanup) {
        setStreamState((previous) => ({
          instanceId,
          status: 'ERROR',
          history: getHistoryForInstance(previous, instanceId),
        }))
      }
    }

    socket.onerror = handleDisconnect
    socket.onclose = handleDisconnect

    return () => {
      closedByCleanup = true
      socket.close()
    }
  }, [instanceId])

  if (!instanceId) {
    return {
      status: 'IDLE',
      history: [],
      latestSnapshot: null,
    }
  }

  const isCurrentInstance = streamState.instanceId === instanceId
  const activeHistory = isCurrentInstance ? streamState.history : []
  const activeStatus: MetricsStreamStatus = isCurrentInstance ? streamState.status : 'CONNECTING'
  const latestSnapshot =
    activeHistory.length > 0 ? activeHistory[activeHistory.length - 1] : null

  return {
    status: activeStatus,
    history: activeHistory,
    latestSnapshot,
  }
}
