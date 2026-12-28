import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { DataTable } from '@/components/data-table/DataTable'
import { useInstances } from '@/hooks/useInstances'
import { useKeyScan } from '@/hooks/useKeyScan'
import { useSavedViewMutations } from '@/hooks/useSavedViews'
import { useKeyMutations, useStringKeyDetail } from '@/hooks/useStringKey'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { KeyBrowser } from './KeyBrowser'
import { buildKeyColumns } from './keyColumns'
import * as keyExport from './keyExport'

vi.mock('@/hooks/useKeyScan', () => ({
  useKeyScan: vi.fn(),
}))

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

vi.mock('@/hooks/useSavedViews', () => ({
  useSavedViewMutations: vi.fn(),
}))

vi.mock('@/hooks/useStringKey', () => ({
  useKeyMutations: vi.fn(),
  useStringKeyDetail: vi.fn(),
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
    useUiStore.setState({ toasts: [] })
    vi.clearAllMocks()
    vi.mocked(useInstances).mockReturnValue({
      data: [
        {
          id: 'local-redis',
          name: 'Local Redis',
          host: 'localhost',
          port: 6379,
          status: 'CONNECTED',
          mode: 'STANDALONE',
          readOnly: false,
        },
      ],
    } as unknown as ReturnType<typeof useInstances>)
    vi.mocked(useKeyMutations).mockReturnValue({
      createKey: { mutateAsync: vi.fn(), isPending: false },
      updateKey: { mutateAsync: vi.fn(), isPending: false },
      deleteKey: { mutateAsync: vi.fn(), isPending: false },
      bulkOperation: { mutateAsync: vi.fn(), isPending: false },
    } as unknown as ReturnType<typeof useKeyMutations>)
    vi.mocked(useSavedViewMutations).mockReturnValue({
      createView: { mutateAsync: vi.fn(), isPending: false },
      deleteView: { mutateAsync: vi.fn(), isPending: false },
    } as unknown as ReturnType<typeof useSavedViewMutations>)
    vi.mocked(useStringKeyDetail).mockReturnValue({
      data: {
        key: 'session:abc',
        type: 'string',
        ttl: -1,
        size: 4,
        memoryUsageBytes: 48,
        encoding: 'utf8',
        valueTruncated: false,
        value: 'test',
      },
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useStringKeyDetail>)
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
    await user.click(screen.getByRole('button', { name: 'Exclude' }))
    const excludeInput = screen.getByLabelText('Key exclude pattern filter')
    await user.clear(input)
    await user.type(input, 'user:*')
    await user.type(excludeInput, '*:temp')
    await user.click(screen.getByRole('button', { name: 'Filter' }))

    expect(useKeyScan).toHaveBeenLastCalledWith(
      expect.objectContaining({
        instanceId: 'local-redis',
        database: 0,
        pattern: 'user:*',
        excludePattern: '*:temp',
        type: undefined,
      }),
    )

    await user.clear(input)
    await user.clear(excludeInput)
    await user.type(input, '   ')
    await user.click(screen.getByRole('button', { name: 'Filter' }))

    expect(useKeyScan).toHaveBeenLastCalledWith(
      expect.objectContaining({
        pattern: '*',
        excludePattern: undefined,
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

  it('givenEmptyScanResultWithHasMore_whenRendered_thenDisplaysContinueMessageAndLoadMoreButton', async () => {
    const user = userEvent.setup()
    const loadMore = vi.fn()
    vi.mocked(useKeyScan).mockReturnValue(
      createMockScanResult({ keys: [], totalEstimate: 5000, hasMore: true, loadMore }),
    )

    renderKeyBrowser()

    expect(screen.queryByText('No keys found matching the current filter.')).not.toBeInTheDocument()
    expect(
      screen.getByText('No matching keys found in this scan batch. More keys remain in the database.'),
    ).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Load More' }))
    expect(loadMore).toHaveBeenCalledTimes(1)
  })

  it('givenOpenKeyDetail_whenKeyLeavesList_thenClosesAndStaysClosedOnSubsequentLoad', async () => {
    const user = userEvent.setup()
    const renderRoutes = () => (
      <MemoryRouter initialEntries={['/instances/local-redis/databases/2/keys']}>
        <Routes>
          <Route path="/instances/:instanceId/databases/:db/keys" element={<KeyBrowser />} />
        </Routes>
      </MemoryRouter>
    )

    vi.mocked(useKeyScan).mockReturnValue(
      createMockScanResult({
        keys: [
          { key: 'session:abc', type: 'string', ttl: -1 },
          { key: 'session:xyz', type: 'string', ttl: 60 },
        ],
      }),
    )

    const { rerender } = render(renderRoutes())

    await user.click(screen.getByRole('button', { name: 'session:abc' }))
    expect(screen.getByLabelText('Key detail panel')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'session:abc' })).toHaveClass('truncate')
    expect(screen.getByRole('button', { name: 'session:abc' })).toHaveAttribute(
      'title',
      'session:abc',
    )

    vi.mocked(useKeyScan).mockReturnValue(
      createMockScanResult({
        keys: [{ key: 'session:xyz', type: 'string', ttl: 60 }],
      }),
    )
    rerender(renderRoutes())
    expect(screen.queryByLabelText('Key detail panel')).not.toBeInTheDocument()

    vi.mocked(useKeyScan).mockReturnValue(
      createMockScanResult({
        keys: [
          { key: 'session:abc', type: 'string', ttl: -1 },
          { key: 'session:xyz', type: 'string', ttl: 60 },
        ],
      }),
    )
    rerender(renderRoutes())
    expect(screen.queryByLabelText('Key detail panel')).not.toBeInTheDocument()
  })

  it('givenOpenKeyDetail_whenFilterChanges_thenClosesKeyDetailPanel', async () => {
    const user = userEvent.setup()
    vi.mocked(useKeyScan).mockReturnValue(
      createMockScanResult({
        keys: [{ key: 'session:abc', type: 'string', ttl: -1 }],
      }),
    )

    renderKeyBrowser()

    await user.click(screen.getByRole('button', { name: 'session:abc' }))
    expect(screen.getByLabelText('Key detail panel')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'session:abc' })).toHaveClass('truncate')
    expect(screen.getByRole('button', { name: 'session:abc' })).toHaveAttribute(
      'title',
      'session:abc',
    )

    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult({ keys: [], totalEstimate: 0 }))
    const patternInput = screen.getByLabelText('Key pattern filter')
    await user.clear(patternInput)
    await user.type(patternInput, '*123')
    await user.click(screen.getByRole('button', { name: 'Filter' }))

    expect(screen.queryByLabelText('Key detail panel')).not.toBeInTheDocument()
  })

  it('givenEmptyKeyListWithCreatedKeyDetail_whenRendered_thenKeepsListPanelInLeftColumn', async () => {
    const user = userEvent.setup()
    const createMutate = vi.fn().mockResolvedValueOnce({
      key: 'new:key',
      type: 'string',
      ttl: -1,
      size: 3,
      memoryUsageBytes: 48,
      encoding: 'utf8',
      valueTruncated: false,
      value: 'val',
    })
    vi.mocked(useKeyMutations).mockReturnValue({
      createKey: { mutateAsync: createMutate, isPending: false },
      updateKey: { mutateAsync: vi.fn(), isPending: false },
      deleteKey: { mutateAsync: vi.fn(), isPending: false },
      bulkOperation: { mutateAsync: vi.fn(), isPending: false },
    } as unknown as ReturnType<typeof useKeyMutations>)
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult({ keys: [], totalEstimate: 0 }))

    renderKeyBrowser()

    await user.click(screen.getByRole('button', { name: 'New Key' }))
    await user.type(screen.getByLabelText('Key Name'), 'new:key')
    await user.type(screen.getByLabelText('Value'), 'val')
    await user.click(screen.getByRole('button', { name: 'Create Key' }))

    const listPanel = screen.getByLabelText('Key list panel')
    const detailPanel = screen.getByLabelText('Key detail panel')
    expect(listPanel).toContainElement(screen.getByText('No keys found matching the current filter.'))
    expect(listPanel.compareDocumentPosition(detailPanel) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
  })

  it('givenPinnedCreatedKey_whenReapplyingSameFilterOrType_thenUnpinsAndClosesWhenAbsent', async () => {
    const user = userEvent.setup()
    const createMutate = vi.fn().mockResolvedValue({
      key: 'new:key',
      type: 'string',
      ttl: -1,
      size: 3,
      memoryUsageBytes: 48,
      encoding: 'utf8',
      valueTruncated: false,
      value: 'val',
    })
    vi.mocked(useKeyMutations).mockReturnValue({
      createKey: { mutateAsync: createMutate, isPending: false },
      updateKey: { mutateAsync: vi.fn(), isPending: false },
      deleteKey: { mutateAsync: vi.fn(), isPending: false },
      bulkOperation: { mutateAsync: vi.fn(), isPending: false },
    } as unknown as ReturnType<typeof useKeyMutations>)
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult({ keys: [], totalEstimate: 0 }))

    renderKeyBrowser()

    await user.click(screen.getByRole('button', { name: 'New Key' }))
    await user.type(screen.getByLabelText('Key Name'), 'new:key')
    await user.type(screen.getByLabelText('Value'), 'val')
    await user.click(screen.getByRole('button', { name: 'Create Key' }))
    expect(screen.getByLabelText('Key detail panel')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Filter' }))
    expect(screen.queryByLabelText('Key detail panel')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'New Key' }))
    await user.type(screen.getByLabelText('Key Name'), 'new:key')
    await user.type(screen.getByLabelText('Value'), 'val')
    await user.click(screen.getByRole('button', { name: 'Create Key' }))
    expect(screen.getByLabelText('Key detail panel')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'All' }))
    expect(screen.queryByLabelText('Key detail panel')).not.toBeInTheDocument()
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

  it('givenWritableInstance_whenSelectingRowsCreatingKeyAndBulkDeleting_thenHandlesFullUs005Flows', async () => {
    const user = userEvent.setup()
    const createMutate = vi
      .fn()
      .mockResolvedValueOnce({
        key: 'new:key',
        type: 'string',
        ttl: 60,
        size: 3,
        memoryUsageBytes: 48,
        encoding: 'utf8',
        valueTruncated: false,
        value: 'val',
      })
      .mockRejectedValueOnce(new Error('fail'))
    const bulkMutate = vi
      .fn()
      .mockResolvedValueOnce({ operation: 'DELETE', requestedCount: 1, affectedCount: 1 })
      .mockRejectedValueOnce(new Error('fail'))
    const deleteMutate = vi.fn().mockResolvedValueOnce(undefined)

    vi.mocked(useKeyMutations).mockReturnValue({
      createKey: { mutateAsync: createMutate, isPending: false },
      updateKey: { mutateAsync: vi.fn(), isPending: false },
      deleteKey: { mutateAsync: deleteMutate, isPending: false },
      bulkOperation: { mutateAsync: bulkMutate, isPending: false },
    } as unknown as ReturnType<typeof useKeyMutations>)
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult())

    renderKeyBrowser()

    await user.click(screen.getByRole('button', { name: 'New Key' }))
    await user.type(screen.getByLabelText('Key Name'), 'new:key')
    await user.type(screen.getByLabelText('Value'), 'val')
    await user.click(screen.getByRole('button', { name: 'Create Key' }))
    expect(createMutate).toHaveBeenCalledWith({
      key: 'new:key',
      value: 'val',
      ttl: undefined,
      type: 'string',
    })

    await user.click(screen.getByRole('button', { name: 'New Key' }))
    await user.type(screen.getByLabelText('Key Name'), 'fail:key')
    await user.click(screen.getByRole('button', { name: 'Create Key' }))
    await user.click(screen.getByRole('button', { name: 'Cancel' }))

    await user.click(screen.getByRole('button', { name: 'session:abc' }))
    expect(screen.getByLabelText('Key detail panel')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'session:abc' })).toHaveClass('truncate')
    expect(screen.getByRole('button', { name: 'session:abc' })).toHaveAttribute(
      'title',
      'session:abc',
    )

    await user.click(screen.getByLabelText('Select key session:abc'))
    await user.click(screen.getByLabelText('Select key session:abc'))
    await user.click(screen.getByLabelText('Select key session:abc'))
    await user.click(screen.getByLabelText('Select key user:101:profile'))

    await user.click(screen.getByRole('button', { name: 'Delete Selected (2)' }))
    await user.click(screen.getByRole('button', { name: 'Cancel' }))

    await user.click(screen.getByRole('button', { name: 'Delete Selected (2)' }))
    await user.click(screen.getByRole('button', { name: 'Delete' }))
    expect(bulkMutate).toHaveBeenCalledWith({
      operation: 'DELETE',
      keys: ['session:abc', 'user:101:profile'],
    })
    expect(screen.queryByLabelText('Key detail panel')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'session:abc' }))
    await user.click(screen.getByLabelText('Select key user:101:profile'))
    await user.click(screen.getByRole('button', { name: 'Delete Selected (1)' }))
    await user.click(screen.getByRole('button', { name: 'Delete' }))

    bulkMutate.mockResolvedValueOnce({ operation: 'DELETE', requestedCount: 1, affectedCount: 1 })
    await user.click(screen.getByRole('button', { name: 'Delete Selected (1)' }))
    await user.click(screen.getByRole('button', { name: 'Delete' }))
    expect(screen.getByLabelText('Key detail panel')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Tree View' }))
    await user.click(screen.getByRole('button', { name: 'session:abc' }))
    expect(screen.getByLabelText('Key detail panel')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Delete Key' }))
    await user.click(screen.getByRole('button', { name: 'Delete' }))
    expect(screen.queryByLabelText('Key detail panel')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'session:abc' }))
    await user.click(screen.getByRole('button', { name: 'Close key detail panel' }))
    expect(screen.queryByLabelText('Key detail panel')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'New Key' }))
    await user.click(screen.getByRole('button', { name: 'Cancel' }))
  })

  it('givenReadOnlyInstance_whenRendered_thenHidesCreateButtonAndSelectionCheckboxes', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: [
        {
          id: 'local-redis',
          name: 'Local Redis',
          host: 'localhost',
          port: 6379,
          status: 'CONNECTED',
          mode: 'STANDALONE',
          readOnly: true,
        },
      ],
    } as unknown as ReturnType<typeof useInstances>)
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult())

    renderKeyBrowser()

    expect(screen.queryByRole('button', { name: 'New Key' })).not.toBeInTheDocument()
    expect(screen.queryByLabelText('Select key session:abc')).not.toBeInTheDocument()
  })

  it('givenUrlQueryParametersSaveViewAndExportActions_whenInteracted_thenSavesViewsAndExportsJsonAndCsv', async () => {
    const user = userEvent.setup()
    const downloadSpy = vi.spyOn(keyExport, 'triggerFileDownload').mockImplementation(() => {})
    const createViewMutate = vi
      .fn()
      .mockResolvedValueOnce({
        id: 'active-sessions',
        name: 'Active Sessions',
        instanceId: 'local-redis',
        database: 2,
        pattern: 'session:*',
        excludePattern: '*:expired',
        type: 'string',
        columns: ['key', 'type', 'ttl', 'size'],
      })
      .mockRejectedValueOnce(new Error('save view failed'))

    vi.mocked(useSavedViewMutations).mockReturnValue({
      createView: { mutateAsync: createViewMutate, isPending: false },
      deleteView: { mutateAsync: vi.fn(), isPending: false },
    } as unknown as ReturnType<typeof useSavedViewMutations>)
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult())

    const { unmount } = renderKeyBrowser(
      '/instances/local-redis/databases/2/keys?pattern=session%3A*&excludePattern=*%3Aexpired&type=string',
    )

    expect(useKeyScan).toHaveBeenLastCalledWith(
      expect.objectContaining({
        instanceId: 'local-redis',
        database: 2,
        pattern: 'session:*',
        excludePattern: '*:expired',
        type: 'string',
      }),
    )

    await user.click(screen.getByRole('button', { name: 'Save View' }))
    await user.type(screen.getByLabelText('View Name'), 'Active Sessions')
    await user.click(screen.getAllByRole('button', { name: 'Save View' })[1])
    expect(createViewMutate).toHaveBeenCalledWith({
      name: 'Active Sessions',
      instanceId: 'local-redis',
      database: 2,
      pattern: 'session:*',
      excludePattern: '*:expired',
      type: 'string',
    })

    await user.click(screen.getByRole('button', { name: 'Save View' }))
    await user.type(screen.getByLabelText('View Name'), 'Failing View')
    await user.click(screen.getAllByRole('button', { name: 'Save View' })[1])
    await user.click(screen.getByRole('button', { name: 'Cancel' }))

    await user.click(screen.getByRole('button', { name: 'Export' }))
    await user.click(screen.getByRole('menuitem', { name: 'Export JSON' }))
    expect(downloadSpy).toHaveBeenCalledWith(
      expect.stringContaining('"count": 2'),
      'local-redis-db2-keys.json',
      'application/json',
    )

    await user.click(screen.getByLabelText('Select key session:abc'))
    await user.click(screen.getByRole('button', { name: 'Export' }))
    await user.click(screen.getByRole('menuitem', { name: 'Export CSV' }))
    expect(downloadSpy).toHaveBeenCalledWith(
      'key,type,ttl\nsession:abc,string,-1',
      'local-redis-db2-keys.csv',
      'text/csv;charset=utf-8',
    )

    unmount()
    renderKeyBrowser('/instances/local-redis/databases/2/keys?pattern=%20&excludePattern=%20&type=invalid')
    expect(useKeyScan).toHaveBeenLastCalledWith(
      expect.objectContaining({
        pattern: '*',
        excludePattern: undefined,
        type: undefined,
      }),
    )

    downloadSpy.mockRestore()
  })

  it('givenBuildKeyColumnsWithoutMeta_whenRenderedInDataTable_thenRendersUncheckedSelectionCheckboxes', () => {
    const columns = buildKeyColumns({
      onToggleSelectKey: vi.fn(),
      onSelectKeyDetail: vi.fn(),
      readOnly: false,
    })

    const { rerender } = render(
      <DataTable
        columns={columns}
        data={[{ key: 'session:abc', type: 'string', ttl: -1 }]}
      />,
    )
    expect(screen.getByLabelText('Select key session:abc')).not.toBeChecked()

    rerender(
      <DataTable
        columns={columns}
        data={[{ key: 'session:abc', type: 'string', ttl: -1 }]}
        meta={{}}
      />,
    )
    expect(screen.getByLabelText('Select key session:abc')).not.toBeChecked()
    expect(screen.getByLabelText('Select all visible keys')).toBeDisabled()
  })

  it('givenVisibleKeys_whenSelectAllCheckboxToggled_thenSelectsAndClearsAllVisibleKeys', async () => {
    const user = userEvent.setup()
    vi.mocked(useKeyScan).mockReturnValue(createMockScanResult())
    renderKeyBrowser()

    const selectAll = screen.getByLabelText('Select all visible keys')
    await user.click(selectAll)
    expect(screen.getByLabelText('Select key user:101:profile')).toBeChecked()
    expect(screen.getByLabelText('Select key session:abc')).toBeChecked()
    expect(screen.getByRole('button', { name: 'Delete Selected (2)' })).toBeInTheDocument()

    await user.click(selectAll)
    expect(screen.getByLabelText('Select key user:101:profile')).not.toBeChecked()
    expect(screen.getByLabelText('Select key session:abc')).not.toBeChecked()
  })
})
