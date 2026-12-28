import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { SavedView } from '@/api/types'
import { useSavedViewMutations, useSavedViews } from '@/hooks/useSavedViews'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { SavedViewsView } from './SavedViewsView'

vi.mock('@/hooks/useSavedViews', () => ({
  useSavedViews: vi.fn(),
  useSavedViewMutations: vi.fn(),
}))

function LocationProbe() {
  const location = useLocation()
  return <p data-testid="location-probe">{`${location.pathname}${location.search}`}</p>
}

function renderSavedViews() {
  return render(
    <MemoryRouter initialEntries={['/views']}>
      <Routes>
        <Route path="/views" element={<SavedViewsView />} />
        <Route path="/instances/:instanceId/databases/:db/keys" element={<LocationProbe />} />
      </Routes>
    </MemoryRouter>,
  )
}

const SAMPLE_VIEWS: SavedView[] = [
  {
    id: 'active-sessions',
    name: 'Active Sessions',
    instanceId: 'local-redis',
    database: 1,
    pattern: 'session:*',
    excludePattern: 'session:*:expired',
    type: 'string',
    columns: ['key', 'type', 'ttl', 'size'],
  },
  {
    id: 'all-keys',
    name: 'All Keys',
    instanceId: 'local-redis',
    database: 0,
    pattern: '*',
    excludePattern: null,
    type: null,
    columns: ['key', 'type', 'ttl', 'size'],
  },
]

describe('SavedViewsView', () => {
  beforeEach(() => {
    useInstanceStore.setState({ activeInstanceId: null, activeDatabase: 0 })
    useUiStore.setState({ toasts: [] })
    vi.clearAllMocks()
    vi.mocked(useSavedViewMutations).mockReturnValue({
      createView: { mutateAsync: vi.fn(), isPending: false },
      deleteView: { mutateAsync: vi.fn(), isPending: false },
    } as unknown as ReturnType<typeof useSavedViewMutations>)
  })

  it('givenLoadingErrorAndEmptyStates_whenRendered_thenDisplaysExpectedFeedback', async () => {
    const user = userEvent.setup()
    const refetchMock = vi.fn()

    vi.mocked(useSavedViews).mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
      refetch: refetchMock,
    } as unknown as ReturnType<typeof useSavedViews>)

    const { unmount } = renderSavedViews()
    expect(screen.getByText('Loading saved views…')).toBeInTheDocument()
    unmount()

    vi.mocked(useSavedViews).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: true,
      refetch: refetchMock,
    } as unknown as ReturnType<typeof useSavedViews>)

    const { unmount: unmountError } = renderSavedViews()
    expect(screen.getByRole('alert')).toHaveTextContent('Failed to load saved views.')
    await user.click(screen.getByRole('button', { name: 'Retry' }))
    expect(refetchMock).toHaveBeenCalledTimes(1)
    unmountError()

    vi.mocked(useSavedViews).mockReturnValue({
      data: [],
      isLoading: false,
      isError: false,
      refetch: refetchMock,
    } as unknown as ReturnType<typeof useSavedViews>)

    renderSavedViews()
    expect(screen.getByText('No saved views yet')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Refresh Views' }))
    expect(refetchMock).toHaveBeenCalledTimes(2)
  })

  it('givenSavedViewsInListAndGridModes_whenSearchedToggledOpenedOrDeleted_thenFiltersAndHandlesActions', async () => {
    const user = userEvent.setup()
    const deleteMutate = vi
      .fn()
      .mockResolvedValueOnce(undefined)
      .mockRejectedValueOnce(new Error('delete error'))

    vi.mocked(useSavedViews).mockReturnValue({
      data: SAMPLE_VIEWS,
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useSavedViews>)
    vi.mocked(useSavedViewMutations).mockReturnValue({
      createView: { mutateAsync: vi.fn(), isPending: false },
      deleteView: { mutateAsync: deleteMutate, isPending: false },
    } as unknown as ReturnType<typeof useSavedViewMutations>)

    const { unmount } = renderSavedViews()

    expect(screen.getByRole('table')).toBeInTheDocument()
    expect(screen.getByText('Showing 2 of 2 views')).toBeInTheDocument()
    expect(screen.getByText('Active Sessions')).toBeInTheDocument()
    expect(screen.getByText('All Keys')).toBeInTheDocument()

    const searchInput = screen.getByLabelText('Search saved views')
    await user.type(searchInput, 'expired')
    expect(screen.getByText('Showing 1 of 2 views')).toBeInTheDocument()
    expect(screen.getByText('Active Sessions')).toBeInTheDocument()
    expect(screen.queryByText('All Keys')).not.toBeInTheDocument()

    await user.clear(searchInput)
    await user.type(searchInput, 'non-matching-query')
    expect(screen.getByText('No saved views match your search.')).toBeInTheDocument()

    await user.clear(searchInput)
    expect(screen.getByText('Showing 2 of 2 views')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Delete view Active Sessions' }))
    await user.click(screen.getByRole('button', { name: 'Cancel' }))

    await user.click(screen.getByRole('button', { name: 'Delete view Active Sessions' }))
    await user.click(screen.getByRole('button', { name: 'Delete' }))
    expect(deleteMutate).toHaveBeenCalledWith('active-sessions')

    await user.click(screen.getByRole('button', { name: 'Grid View' }))
    expect(screen.queryByRole('table')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Delete view All Keys' }))
    await user.click(screen.getByRole('button', { name: 'Delete' }))
    expect(deleteMutate).toHaveBeenCalledWith('all-keys')

    await user.click(screen.getByRole('button', { name: 'List View' }))
    expect(screen.getByRole('table')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Open view Active Sessions' }))
    expect(useInstanceStore.getState().activeInstanceId).toBe('local-redis')
    expect(useInstanceStore.getState().activeDatabase).toBe(1)
    expect(screen.getByTestId('location-probe')).toHaveTextContent(
      '/instances/local-redis/databases/1/keys?pattern=session%3A*&excludePattern=session%3A*%3Aexpired&type=string',
    )
    unmount()

    renderSavedViews()
    await user.click(screen.getByRole('button', { name: 'Grid View' }))
    await user.click(screen.getByRole('button', { name: 'Open view All Keys' }))
    expect(screen.getByTestId('location-probe')).toHaveTextContent(
      '/instances/local-redis/databases/0/keys?pattern=*',
    )
  })

  it('givenSavedViewName_whenClickedInListOrGridView_thenOpensViewInKeyBrowser', async () => {
    const user = userEvent.setup()
    vi.mocked(useSavedViews).mockReturnValue({
      data: SAMPLE_VIEWS,
      isLoading: false,
      isError: false,
      refetch: vi.fn(),
    } as unknown as ReturnType<typeof useSavedViews>)

    const { unmount } = renderSavedViews()
    await user.click(screen.getByRole('button', { name: 'Active Sessions' }))
    expect(useInstanceStore.getState().activeInstanceId).toBe('local-redis')
    expect(useInstanceStore.getState().activeDatabase).toBe(1)
    expect(screen.getByTestId('location-probe')).toHaveTextContent(
      '/instances/local-redis/databases/1/keys?pattern=session%3A*&excludePattern=session%3A*%3Aexpired&type=string',
    )
    unmount()

    renderSavedViews()
    await user.click(screen.getByRole('button', { name: 'Grid View' }))
    await user.click(screen.getByRole('button', { name: 'All Keys' }))
    expect(useInstanceStore.getState().activeDatabase).toBe(0)
    expect(screen.getByTestId('location-probe')).toHaveTextContent(
      '/instances/local-redis/databases/0/keys?pattern=*',
    )
  })
})
