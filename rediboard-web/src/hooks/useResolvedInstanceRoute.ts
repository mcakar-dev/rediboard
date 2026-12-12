import { useEffect } from 'react'
import { useParams } from 'react-router-dom'
import { useInstances } from '@/hooks/useInstances'
import {
  DEFAULT_DATABASE_INDEX,
  isValidDatabaseIndex,
  useInstanceStore,
} from '@/stores/instanceStore'

export interface UseResolvedInstanceRouteOptions {
  includeDatabase?: boolean
}

export function useResolvedInstanceRoute(options?: UseResolvedInstanceRouteOptions) {
  const includeDatabase = options?.includeDatabase ?? true
  const { instanceId: routeInstanceId, db: routeDb } = useParams<{
    instanceId?: string
    db?: string
  }>()
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) =>
    includeDatabase ? state.activeDatabase : DEFAULT_DATABASE_INDEX,
  )
  const setActiveInstanceId = useInstanceStore((state) => state.setActiveInstanceId)
  const setActiveDatabase = useInstanceStore((state) => state.setActiveDatabase)
  const parsedRouteDb =
    routeDb !== undefined && /^\d+$/.test(routeDb) ? Number(routeDb) : Number.NaN
  const hasValidRouteDb = isValidDatabaseIndex(parsedRouteDb)

  useEffect(() => {
    const state = useInstanceStore.getState()
    if (routeInstanceId && routeInstanceId !== state.activeInstanceId) {
      setActiveInstanceId(routeInstanceId)
    }
    if (hasValidRouteDb && parsedRouteDb !== state.activeDatabase) {
      setActiveDatabase(parsedRouteDb)
    }
  }, [routeInstanceId, hasValidRouteDb, parsedRouteDb, setActiveInstanceId, setActiveDatabase])

  const resolvedInstanceId = routeInstanceId ?? activeInstanceId
  const resolvedDatabase = hasValidRouteDb ? parsedRouteDb : activeDatabase
  const { data: instances } = useInstances()
  const activeInstance = instances?.find((instance) => instance.id === resolvedInstanceId)

  return {
    resolvedInstanceId,
    resolvedDatabase,
    activeInstance,
    isReadOnly: Boolean(activeInstance?.readOnly),
  }
}
