import { create } from 'zustand'
import type { InstanceSummary } from '@/api/types'

export const ACTIVE_INSTANCE_STORAGE_KEY = 'rediboard-active-instance'
export const ACTIVE_DATABASE_STORAGE_KEY = 'rediboard-active-database'
export const MIN_DATABASE_INDEX = 0
export const MAX_DATABASE_INDEX = 15
export const DEFAULT_DATABASE_INDEX = 0

function safeGetItem(key: string): string | null {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

function safeSetItem(key: string, value: string): void {
  try {
    localStorage.setItem(key, value)
  } catch {
    // Storage unavailable — state remains in memory.
  }
}

function safeRemoveItem(key: string): void {
  try {
    localStorage.removeItem(key)
  } catch {
    // Storage unavailable — state remains in memory.
  }
}

export function isValidDatabaseIndex(database: number): boolean {
  return Number.isInteger(database) && database >= MIN_DATABASE_INDEX && database <= MAX_DATABASE_INDEX
}

export function loadStoredInstanceId(): string | null {
  const stored = safeGetItem(ACTIVE_INSTANCE_STORAGE_KEY)
  return stored && stored.trim().length > 0 ? stored : null
}

export function loadStoredDatabase(): number {
  const stored = safeGetItem(ACTIVE_DATABASE_STORAGE_KEY)
  if (stored === null || stored.trim().length === 0) {
    return DEFAULT_DATABASE_INDEX
  }
  const parsed = Number(stored)
  return isValidDatabaseIndex(parsed) ? parsed : DEFAULT_DATABASE_INDEX
}

interface InstanceState {
  activeInstanceId: string | null
  activeDatabase: number
  setActiveInstanceId: (instanceId: string | null) => void
  setActiveDatabase: (database: number) => void
  syncInstances: (instances: InstanceSummary[]) => void
}

export const useInstanceStore = create<InstanceState>((set, get) => ({
  activeInstanceId: loadStoredInstanceId(),
  activeDatabase: loadStoredDatabase(),
  setActiveInstanceId: (instanceId) => {
    const normalized = instanceId && instanceId.trim().length > 0 ? instanceId : null
    if (normalized === null) {
      safeRemoveItem(ACTIVE_INSTANCE_STORAGE_KEY)
    } else {
      safeSetItem(ACTIVE_INSTANCE_STORAGE_KEY, normalized)
    }
    set({ activeInstanceId: normalized })
  },
  setActiveDatabase: (database) => {
    if (!isValidDatabaseIndex(database)) {
      return
    }
    safeSetItem(ACTIVE_DATABASE_STORAGE_KEY, String(database))
    set({ activeDatabase: database })
  },
  syncInstances: (instances) => {
    if (instances.length === 0) {
      return
    }
    const currentId = get().activeInstanceId
    const exists = currentId !== null && instances.some((instance) => instance.id === currentId)
    if (!exists) {
      const fallbackId = instances[0].id
      safeSetItem(ACTIVE_INSTANCE_STORAGE_KEY, fallbackId)
      set({ activeInstanceId: fallbackId })
    }
  },
}))
