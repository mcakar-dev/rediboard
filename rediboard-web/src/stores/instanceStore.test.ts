import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import {
  ACTIVE_DATABASE_STORAGE_KEY,
  ACTIVE_INSTANCE_STORAGE_KEY,
  DEFAULT_DATABASE_INDEX,
  isValidDatabaseIndex,
  loadStoredDatabase,
  loadStoredInstanceId,
  useInstanceStore,
} from './instanceStore'

const SAMPLE_INSTANCES: InstanceSummary[] = [
  {
    id: 'local-redis',
    name: 'Local Redis',
    host: 'localhost',
    port: 6379,
    status: 'CONNECTED',
    mode: 'STANDALONE',
    readOnly: false,
  },
  {
    id: 'staging-redis',
    name: 'Staging Redis',
    host: 'staging.local',
    port: 6380,
    status: 'CONNECTED',
    mode: 'STANDALONE',
    readOnly: true,
  },
]

describe('isValidDatabaseIndex', () => {
  it('givenValidBoundaryDatabaseIndices_whenValidated_thenReturnsTrue', () => {
    expect(isValidDatabaseIndex(0)).toBe(true)
    expect(isValidDatabaseIndex(15)).toBe(true)
  })

  it('givenOutOfRangeOrNonIntegerDatabaseIndices_whenValidated_thenReturnsFalse', () => {
    expect(isValidDatabaseIndex(-1)).toBe(false)
    expect(isValidDatabaseIndex(16)).toBe(false)
    expect(isValidDatabaseIndex(1.5)).toBe(false)
    expect(isValidDatabaseIndex(Number.NaN)).toBe(false)
  })
})

describe('loadStoredInstanceId', () => {
  beforeEach(() => {
    localStorage.clear()
  })

  it('givenNoStoredInstanceId_whenLoaded_thenReturnsNull', () => {
    expect(loadStoredInstanceId()).toBeNull()
  })

  it('givenBlankStoredInstanceId_whenLoaded_thenReturnsNull', () => {
    localStorage.setItem(ACTIVE_INSTANCE_STORAGE_KEY, '   ')

    expect(loadStoredInstanceId()).toBeNull()
  })

  it('givenValidStoredInstanceId_whenLoaded_thenReturnsStoredId', () => {
    localStorage.setItem(ACTIVE_INSTANCE_STORAGE_KEY, 'local-redis')

    expect(loadStoredInstanceId()).toBe('local-redis')
  })

  it('givenLocalStorageAccessThrows_whenLoaded_thenReturnsNull', () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('blocked', 'SecurityError')
    })

    expect(loadStoredInstanceId()).toBeNull()

    vi.restoreAllMocks()
  })
})

describe('loadStoredDatabase', () => {
  beforeEach(() => {
    localStorage.clear()
  })

  it('givenNoStoredDatabase_whenLoaded_thenReturnsDefaultDatabaseZero', () => {
    expect(loadStoredDatabase()).toBe(DEFAULT_DATABASE_INDEX)
  })

  it('givenBlankStoredDatabase_whenLoaded_thenReturnsDefaultDatabaseZero', () => {
    localStorage.setItem(ACTIVE_DATABASE_STORAGE_KEY, '  ')

    expect(loadStoredDatabase()).toBe(DEFAULT_DATABASE_INDEX)
  })

  it('givenValidStoredDatabase_whenLoaded_thenReturnsParsedDatabaseIndex', () => {
    localStorage.setItem(ACTIVE_DATABASE_STORAGE_KEY, '7')

    expect(loadStoredDatabase()).toBe(7)
  })

  it('givenOutOfRangeOrNonNumericStoredDatabase_whenLoaded_thenReturnsDefaultDatabaseZero', () => {
    localStorage.setItem(ACTIVE_DATABASE_STORAGE_KEY, '20')
    expect(loadStoredDatabase()).toBe(DEFAULT_DATABASE_INDEX)

    localStorage.setItem(ACTIVE_DATABASE_STORAGE_KEY, 'abc')
    expect(loadStoredDatabase()).toBe(DEFAULT_DATABASE_INDEX)
  })
})

describe('useInstanceStore', () => {
  beforeEach(() => {
    localStorage.clear()
    useInstanceStore.setState({
      activeInstanceId: null,
      activeDatabase: DEFAULT_DATABASE_INDEX,
    })
  })

  it('givenValidInstanceId_whenSetActiveInstanceIdCalled_thenUpdatesStateAndPersistsToStorage', () => {
    useInstanceStore.getState().setActiveInstanceId('staging-redis')

    expect(useInstanceStore.getState().activeInstanceId).toBe('staging-redis')
    expect(localStorage.getItem(ACTIVE_INSTANCE_STORAGE_KEY)).toBe('staging-redis')
  })

  it('givenNullOrBlankInstanceId_whenSetActiveInstanceIdCalled_thenClearsStateAndRemovesFromStorage', () => {
    useInstanceStore.getState().setActiveInstanceId('local-redis')
    useInstanceStore.getState().setActiveInstanceId('   ')

    expect(useInstanceStore.getState().activeInstanceId).toBeNull()
    expect(localStorage.getItem(ACTIVE_INSTANCE_STORAGE_KEY)).toBeNull()

    useInstanceStore.getState().setActiveInstanceId(null)
    expect(useInstanceStore.getState().activeInstanceId).toBeNull()
  })

  it('givenStorageRemoveItemThrows_whenSetActiveInstanceIdCalledWithNull_thenStillClearsInMemoryState', () => {
    useInstanceStore.setState({ activeInstanceId: 'local-redis' })
    vi.spyOn(Storage.prototype, 'removeItem').mockImplementation(() => {
      throw new DOMException('blocked', 'SecurityError')
    })

    useInstanceStore.getState().setActiveInstanceId(null)

    expect(useInstanceStore.getState().activeInstanceId).toBeNull()
    vi.restoreAllMocks()
  })

  it('givenValidDatabaseIndex_whenSetActiveDatabaseCalled_thenUpdatesStateAndPersistsToStorage', () => {
    useInstanceStore.getState().setActiveDatabase(12)

    expect(useInstanceStore.getState().activeDatabase).toBe(12)
    expect(localStorage.getItem(ACTIVE_DATABASE_STORAGE_KEY)).toBe('12')
  })

  it('givenInvalidDatabaseIndex_whenSetActiveDatabaseCalled_thenIgnoresChange', () => {
    useInstanceStore.getState().setActiveDatabase(5)
    useInstanceStore.getState().setActiveDatabase(16)
    useInstanceStore.getState().setActiveDatabase(-1)

    expect(useInstanceStore.getState().activeDatabase).toBe(5)
    expect(localStorage.getItem(ACTIVE_DATABASE_STORAGE_KEY)).toBe('5')
  })

  it('givenStorageSetItemThrows_whenSetActiveDatabaseCalled_thenStillUpdatesInMemoryState', () => {
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('quota exceeded', 'QuotaExceededError')
    })

    useInstanceStore.getState().setActiveDatabase(3)

    expect(useInstanceStore.getState().activeDatabase).toBe(3)
    vi.restoreAllMocks()
  })

  it('givenEmptyInstancesList_whenSyncInstancesCalled_thenDoesNotChangeActiveInstanceId', () => {
    useInstanceStore.setState({ activeInstanceId: 'local-redis' })

    useInstanceStore.getState().syncInstances([])

    expect(useInstanceStore.getState().activeInstanceId).toBe('local-redis')
  })

  it('givenNoActiveInstanceSelected_whenSyncInstancesCalled_thenSelectsFirstConfiguredInstance', () => {
    useInstanceStore.getState().syncInstances(SAMPLE_INSTANCES)

    expect(useInstanceStore.getState().activeInstanceId).toBe('local-redis')
    expect(localStorage.getItem(ACTIVE_INSTANCE_STORAGE_KEY)).toBe('local-redis')
  })

  it('givenStaleActiveInstanceId_whenSyncInstancesCalled_thenFallsBackToFirstConfiguredInstance', () => {
    useInstanceStore.setState({ activeInstanceId: 'removed-redis' })

    useInstanceStore.getState().syncInstances(SAMPLE_INSTANCES)

    expect(useInstanceStore.getState().activeInstanceId).toBe('local-redis')
  })

  it('givenExistingActiveInstanceIdInList_whenSyncInstancesCalled_thenPreservesSelection', () => {
    useInstanceStore.setState({ activeInstanceId: 'staging-redis' })

    useInstanceStore.getState().syncInstances(SAMPLE_INSTANCES)

    expect(useInstanceStore.getState().activeInstanceId).toBe('staging-redis')
  })
})
