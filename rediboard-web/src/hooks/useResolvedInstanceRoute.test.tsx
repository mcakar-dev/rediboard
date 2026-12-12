import { renderHook } from '@testing-library/react'
import type { ReactNode } from 'react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useInstances } from '@/hooks/useInstances'
import { useInstanceStore } from '@/stores/instanceStore'
import { useResolvedInstanceRoute } from './useResolvedInstanceRoute'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

const mockedUseInstances = vi.mocked(useInstances)

function createWrapper(initialPath: string, routePath: string) {
  return function Wrapper({ children }: { children: ReactNode }) {
    return (
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route path={routePath} element={children} />
        </Routes>
      </MemoryRouter>
    )
  }
}

describe('useResolvedInstanceRoute', () => {
  beforeEach(() => {
    useInstanceStore.setState({ activeInstanceId: 'stored-id', activeDatabase: 1 })
    mockedUseInstances.mockReturnValue({
      data: [
        {
          id: 'route-id',
          name: 'Route Redis',
          host: 'localhost',
          port: 6379,
          ssl: false,
          readOnly: true,
          mode: 'STANDALONE',
          status: 'CONNECTED',
        },
      ],
    } as unknown as ReturnType<typeof useInstances>)
  })

  it('givenRouteParams_whenRendered_thenSyncsStoreAndResolvesReadOnlyInstance', () => {
    const { result } = renderHook(() => useResolvedInstanceRoute(), {
      wrapper: createWrapper('/instances/route-id/databases/4/keys', '/instances/:instanceId/databases/:db/keys'),
    })

    expect(result.current.resolvedInstanceId).toBe('route-id')
    expect(result.current.resolvedDatabase).toBe(4)
    expect(result.current.activeInstance?.name).toBe('Route Redis')
    expect(result.current.isReadOnly).toBe(true)
    expect(useInstanceStore.getState().activeInstanceId).toBe('route-id')
    expect(useInstanceStore.getState().activeDatabase).toBe(4)
  })

  it('givenNoRouteParamsAndMatchingStore_whenRendered_thenFallsBackToStoreValues', () => {
    useInstanceStore.setState({ activeInstanceId: 'stored-id', activeDatabase: 2 })
    mockedUseInstances.mockReturnValue({
      data: undefined,
    } as unknown as ReturnType<typeof useInstances>)

    const { result } = renderHook(() => useResolvedInstanceRoute(), {
      wrapper: createWrapper('/keys', '/keys'),
    })

    expect(result.current.resolvedInstanceId).toBe('stored-id')
    expect(result.current.resolvedDatabase).toBe(2)
    expect(result.current.activeInstance).toBeUndefined()
    expect(result.current.isReadOnly).toBe(false)
  })

  it('givenNonNumericOrWhitespaceDbAndIncludeDatabaseFalse_whenRendered_thenIgnoresInvalidDbAndUsesDefaultDb', () => {
    useInstanceStore.setState({ activeInstanceId: 'stored-id', activeDatabase: 7 })
    mockedUseInstances.mockReturnValue({
      data: undefined,
    } as unknown as ReturnType<typeof useInstances>)

    const { result: whitespaceResult } = renderHook(() => useResolvedInstanceRoute(), {
      wrapper: createWrapper('/instances/route-id/databases/%20/keys', '/instances/:instanceId/databases/:db/keys'),
    })

    expect(whitespaceResult.current.resolvedDatabase).toBe(7)
    expect(useInstanceStore.getState().activeDatabase).toBe(7)

    const { result: ignoredDbResult } = renderHook(
      () => useResolvedInstanceRoute({ includeDatabase: false }),
      {
        wrapper: createWrapper('/dashboard', '/dashboard'),
      },
    )

    expect(ignoredDbResult.current.resolvedInstanceId).toBe('route-id')
    expect(ignoredDbResult.current.resolvedDatabase).toBe(0)
  })
})
