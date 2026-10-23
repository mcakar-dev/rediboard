import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useKeyScan } from '@/hooks/useKeyScan'
import { useInstanceStore } from '@/stores/instanceStore'
import { KeyBrowser } from './KeyBrowser'

vi.mock('@/hooks/useKeyScan', () => ({
  useKeyScan: vi.fn(),
}))

function createMockScanResult(overrides: Partial<ReturnType<typeof useKeyScan>> = {}) {
  return {
    keys: [
      { key: 'user:101:profile', type: 'hash', ttl: 3600 },
      { key: 'session:abc', type: 'string', ttl: -1 },
    ],
    totalEstimate: 25,
    hasMore: false,
    isLoading: false,
    isFetchingNextPage: false,
    isError: false,
    loadMore: vi.fn(),
    refetch: vi.fn(),
    ...overrides,
  } as unknown as ReturnType<typeof useKeyScan>
}

function renderKeyBrowser(initialEntry = '/instances/local-redis/databases/2/keys') {
  return render(
    <MemoryRouter initialEntries={[initialEntry]}>
      <Routes>
        <Route path="/keys" element={<KeyBrowser />} />
        <Route path="/instances/:instanceId/databases/:db/keys" element={<KeyBrowser />} />
      </Routes>
    </MemoryRouter>,
  )
}

describe('KeyBrowser', () => {
  beforeEach(() => {
    localStorage.clear()
    useInstanceStore.setState({ activeInstanceId: 'local-redis', activeDatabase: 0 })
    vi.clearAllMocks()
  })

  it('givenNoActiveOrRouteInstance_whenRendered_thenPromptsToSelectInstance', () => {
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult({ keys: [] }))

    renderKeyBrowser('/keys')

    expect(screen.getByText('Select an instance to browse keys.')).toBeInTheDocument()
  })

  it('givenRouteParams_whenRendered_thenSyncsStoreAndRendersFlatTableByDefault', () => {
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult())

    renderKeyBrowser('/instances/prod-redis/databases/4/keys')

    expect(useInstanceStore.getState().activeInstanceId).toBe('prod-redis')
    expect(useInstanceStore.getState().activeDatabase).toBe(4)
    expect(screen.getByText('Showing 2 keys (est. total: 25)')).toBeInTheDocument()
    expect(screen.getByText('user:101:profile')).toBeInTheDocument()
    expect(screen.getByText('3600s')).toBeInTheDocument()
    expect(screen.getByText('No Limit')).toBeInTheDocument()
  })

  it('givenFlatAndTreeToggle_whenTreeViewClicked_thenSwitchesBetweenTreeAndFlatViews', async () => {
    const user = userEvent.setup()
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult())
    renderKeyBrowser()

    await user.click(screen.getByRole('button', { name: 'Tree View' }))
    expect(screen.getByRole('tree', { name: 'Key namespace tree' })).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Flat View' }))
    expect(screen.queryByRole('tree', { name: 'Key namespace tree' })).not.toBeInTheDocument()
  })

  it('givenPatternFormAndTypeFilterPills_whenSubmittedAndClicked_thenUpdatesUseKeyScanParams', async () => {
    const user = userEvent.setup()
    const refetch = vi.fn()
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult({ refetch }))
    renderKeyBrowser('/keys')

    const input = screen.getByLabelText('Key pattern filter')
    await user.clear(input)
    await user.type(input, 'user:*')
    await user.click(screen.getByRole('button', { name: 'Filter' }))

    expect(useKeyScan).toHaveBeenLastCalledWith(
      expect.objectContaining({
        instanceId: 'local-redis',
        database: 0,
        pattern: 'user:*',
        type: undefined,
      }),
    )

    await user.clear(input)
    await user.type(input, '   ')
    await user.click(screen.getByRole('button', { name: 'Filter' }))

    expect(useKeyScan).toHaveBeenLastCalledWith(
      expect.objectContaining({
        pattern: '*',
      }),
    )

    await user.click(screen.getByRole('button', { name: 'hash' }))
    expect(useKeyScan).toHaveBeenLastCalledWith(
      expect.objectContaining({
        type: 'hash',
      }),
    )

    await user.click(screen.getByRole('button', { name: 'Refresh' }))
    expect(refetch).toHaveBeenCalledTimes(1)
  })

  it('givenLoadingState_whenRendered_thenDisplaysScanningMessage', () => {
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult({ isLoading: true, keys: [] }))

    renderKeyBrowser()

    expect(screen.getByText('Scanning keys…')).toBeInTheDocument()
  })

  it('givenErrorState_whenRetryClicked_thenInvokesRefetch', async () => {
    const user = userEvent.setup()
    const refetch = vi.fn()
    vi.mocked(useKeyScan).mockReturnValue(
      createMockScanResult({ isError: true, keys: [], refetch }),
    )

    renderKeyBrowser()

    expect(screen.getByRole('alert')).toHaveTextContent('Failed to scan keys.')
    await user.click(screen.getByRole('button', { name: 'Retry' }))
    expect(refetch).toHaveBeenCalledTimes(1)
  })

  it('givenEmptyScanResult_whenRendered_thenDisplaysEmptyMessage', () => {
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult({ keys: [], totalEstimate: 0 }))

    renderKeyBrowser()

    expect(screen.getByText('No keys found matching the current filter.')).toBeInTheDocument()
  })

  it('givenHasMorePages_whenLoadMoreClickedAndFetchingNextPage_thenCallsLoadMoreAndShowsLoadingText', async () => {
    const user = userEvent.setup()
    const loadMore = vi.fn()
    vi.mocked(useKeyScan).mockReturnValue(
      createMockScanResult({ hasMore: true, loadMore }),
    )

    const { rerender } = render(
      <MemoryRouter initialEntries={['/keys']}>
        <Routes>
          <Route path="/keys" element={<KeyBrowser />} />
        </Routes>
      </MemoryRouter>,
    )

    const loadMoreButton = screen.getByRole('button', { name: 'Load More' })
    await user.click(loadMoreButton)
    expect(loadMore).toHaveBeenCalledTimes(1)

    vi.mocked(useKeyScan).mockReturnValue(
      createMockScanResult({ hasMore: true, isFetchingNextPage: true, loadMore }),
    )
    rerender(
      <MemoryRouter initialEntries={['/keys']}>
        <Routes>
          <Route path="/keys" element={<KeyBrowser />} />
        </Routes>
      </MemoryRouter>,
    )

    const loadingButton = screen.getByRole('button', { name: 'Loading more…' })
    expect(loadingButton).toBeDisabled()
  })
})
