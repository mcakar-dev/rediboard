import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api/client'
import {
  useCollectionKeyMutations,
  useHashKeyDetail,
  useSetKeyDetail,
} from '@/hooks/useCollectionKey'
import {
  useListKeyDetail,
  useOrderedKeyMutations,
  useZSetKeyDetail,
} from '@/hooks/useOrderedKey'
import { useStreamKeyDetail, useStreamKeyMutations } from '@/hooks/useStreamKey'
import { useKeyMutations, useStringKeyDetail } from '@/hooks/useStringKey'
import { useUiStore } from '@/stores/uiStore'
import { KeyDetailPanel } from './KeyDetailPanel'

vi.mock('@/hooks/useStringKey', () => ({
  useStringKeyDetail: vi.fn(),
  useKeyMutations: vi.fn(),
}))

vi.mock('@/hooks/useCollectionKey', () => ({
  useHashKeyDetail: vi.fn(),
  useSetKeyDetail: vi.fn(),
  useCollectionKeyMutations: vi.fn(),
}))

vi.mock('@/hooks/useOrderedKey', () => ({
  useListKeyDetail: vi.fn(),
  useZSetKeyDetail: vi.fn(),
  useOrderedKeyMutations: vi.fn(),
}))

vi.mock('@/hooks/useStreamKey', () => ({
  useStreamKeyDetail: vi.fn(),
  useStreamKeyMutations: vi.fn(),
}))

function createMockMutations(overrides: Partial<Record<string, unknown>> = {}) {
  return {
    createKey: { mutateAsync: vi.fn(), isPending: false },
    updateKey: { mutateAsync: vi.fn(), isPending: false },
    deleteKey: { mutateAsync: vi.fn(), isPending: false },
    bulkOperation: { mutateAsync: vi.fn(), isPending: false },
    ...overrides,
  } as unknown as ReturnType<typeof useKeyMutations>
}

function createMockCollectionMutations(overrides: Partial<Record<string, unknown>> = {}) {
  return {
    upsertHashField: { mutateAsync: vi.fn(), isPending: false },
    deleteHashField: { mutateAsync: vi.fn(), isPending: false },
    addSetMembers: { mutateAsync: vi.fn(), isPending: false },
    removeSetMember: { mutateAsync: vi.fn(), isPending: false },
    ...overrides,
  } as unknown as ReturnType<typeof useCollectionKeyMutations>
}

function createMockOrderedMutations(overrides: Partial<Record<string, unknown>> = {}) {
  return {
    pushListElements: { mutateAsync: vi.fn(), isPending: false },
    updateListElement: { mutateAsync: vi.fn(), isPending: false },
    removeListElement: { mutateAsync: vi.fn(), isPending: false },
    upsertZSetMember: { mutateAsync: vi.fn(), isPending: false },
    removeZSetMember: { mutateAsync: vi.fn(), isPending: false },
    ...overrides,
  } as unknown as ReturnType<typeof useOrderedKeyMutations>
}

function createMockStreamMutations(overrides: Partial<Record<string, unknown>> = {}) {
  return {
    addStreamEntry: { mutateAsync: vi.fn(), isPending: false },
    deleteStreamEntry: { mutateAsync: vi.fn(), isPending: false },
    ...overrides,
  } as unknown as ReturnType<typeof useStreamKeyMutations>
}

describe('KeyDetailPanel', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
    vi.clearAllMocks()
    vi.mocked(useKeyMutations).mockReturnValue(createMockMutations())
    vi.mocked(useCollectionKeyMutations).mockReturnValue(createMockCollectionMutations())
    vi.mocked(useOrderedKeyMutations).mockReturnValue(createMockOrderedMutations())
    vi.mocked(useStreamKeyMutations).mockReturnValue(createMockStreamMutations())
    vi.mocked(useHashKeyDetail).mockReturnValue({
      entries: [],
      fieldCount: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: false,
      loadMore: vi.fn(),
    } as unknown as ReturnType<typeof useHashKeyDetail>)
    vi.mocked(useSetKeyDetail).mockReturnValue({
      members: [],
      size: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: false,
      loadMore: vi.fn(),
    } as unknown as ReturnType<typeof useSetKeyDetail>)
    vi.mocked(useListKeyDetail).mockReturnValue({
      elements: [],
      length: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: false,
      loadMore: vi.fn(),
    } as unknown as ReturnType<typeof useListKeyDetail>)
    vi.mocked(useZSetKeyDetail).mockReturnValue({
      members: [],
      size: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: false,
      loadMore: vi.fn(),
    } as unknown as ReturnType<typeof useZSetKeyDetail>)
    vi.mocked(useStreamKeyDetail).mockReturnValue({
      entries: [],
      length: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: false,
      loadMore: vi.fn(),
    } as unknown as ReturnType<typeof useStreamKeyDetail>)
  })

  it('givenLoadingErrorAndUnsupportedKey_whenRendered_thenHandles404TransientRetryAndUnsupportedState', async () => {
    const user = userEvent.setup()
    const onDeleted = vi.fn()
    const refetchString = vi.fn()
    vi.mocked(useStringKeyDetail).mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
      error: null,
      refetch: refetchString,
    } as unknown as ReturnType<typeof useStringKeyDetail>)

    const { rerender } = render(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'session:1', type: 'string', ttl: 120 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(screen.getByText('Loading key value…')).toBeInTheDocument()

    vi.mocked(useStringKeyDetail).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: true,
      error: new ApiError('Redis connection unavailable', 503),
      refetch: refetchString,
    } as unknown as ReturnType<typeof useStringKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'session:1', type: 'string', ttl: 12 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(screen.getByLabelText('Key detail panel')).toBeInTheDocument()
    expect(screen.getByRole('alert')).toHaveTextContent('Redis connection unavailable')
    expect(onDeleted).not.toHaveBeenCalled()
    await user.click(screen.getByRole('button', { name: 'Retry' }))
    expect(refetchString).toHaveBeenCalledTimes(1)

    vi.mocked(useStringKeyDetail).mockReturnValue({
      data: {
        key: 'session:1',
        type: 'string',
        ttl: 12,
        size: 52,
        memoryUsageBytes: 120,
        encoding: 'utf8',
        valueTruncated: false,
        value: 'stale-value',
      },
      isLoading: false,
      isError: true,
      error: new ApiError('Key not found: session:1', 404),
      refetch: refetchString,
    } as unknown as ReturnType<typeof useStringKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'session:1', type: 'string', ttl: 12 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(screen.queryByLabelText('Key detail panel')).not.toBeInTheDocument()
    expect(onDeleted).toHaveBeenCalledTimes(1)
    expect(useUiStore.getState().toasts[0]?.message).toBe('Key "session:1" no longer exists')

    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'doc:json', type: 'json', ttl: -1 }}
        readOnly={true}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(
      screen.getByText("Editing 'json' keys is not currently supported."),
    ).toBeInTheDocument()
    expect(screen.getByText('Read-Only')).toBeInTheDocument()

    const writeText = vi.fn().mockResolvedValue(undefined)
    Object.defineProperty(navigator, 'clipboard', {
      configurable: true,
      value: { writeText },
    })
    await user.click(screen.getByRole('button', { name: 'Copy key name' }))
    expect(writeText).toHaveBeenCalledWith('doc:json')
  })

  it('givenStringKeyDetail_whenSaveSetTtlPersistAndDeleteCalled_thenExecutesMutationsAndToasts', async () => {
    const user = userEvent.setup()
    const updateMutate = vi.fn().mockResolvedValueOnce({}).mockRejectedValueOnce(new Error('fail'))
    const bulkMutate = vi
      .fn()
      .mockResolvedValueOnce({})
      .mockRejectedValueOnce(new Error('fail'))
      .mockResolvedValueOnce({})
      .mockRejectedValueOnce(new Error('fail'))
    const deleteMutate = vi.fn().mockRejectedValueOnce(new Error('fail')).mockResolvedValueOnce({})
    const onDeleted = vi.fn()

    vi.mocked(useKeyMutations).mockReturnValue(
      createMockMutations({
        updateKey: { mutateAsync: updateMutate, isPending: false },
        bulkOperation: { mutateAsync: bulkMutate, isPending: false },
        deleteKey: { mutateAsync: deleteMutate, isPending: false },
      }),
    )

    vi.mocked(useStringKeyDetail).mockReturnValue({
      data: {
        key: 'session:1',
        type: 'string',
        ttl: 60,
        size: 5,
        memoryUsageBytes: 64,
        encoding: 'utf8',
        valueTruncated: false,
        value: 'hello',
      },
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useStringKeyDetail>)

    render(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'session:1', type: 'string', ttl: 60 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )

    const editor = screen.getByLabelText('String key value editor')
    await user.type(editor, '!')
    await user.click(screen.getByRole('button', { name: 'Save Value' }))
    expect(updateMutate).toHaveBeenCalledWith({
      name: 'session:1',
      payload: { value: 'hello!' },
    })

    await user.click(screen.getByRole('button', { name: 'Save Value' }))

    const ttlInput = screen.getByLabelText('TTL (s):')
    await user.clear(ttlInput)
    await user.type(ttlInput, '0')
    await user.click(screen.getByRole('button', { name: 'Set TTL' }))
    expect(screen.getByRole('alert')).toHaveTextContent('TTL must be a positive integer (seconds).')

    await user.clear(ttlInput)
    await user.type(ttlInput, '120')
    await user.click(screen.getByRole('button', { name: 'Set TTL' }))
    expect(bulkMutate).toHaveBeenCalledWith({
      operation: 'SET_TTL',
      keys: ['session:1'],
      ttl: 120,
    })

    await user.click(screen.getByRole('button', { name: 'Set TTL' }))

    await user.click(screen.getByRole('button', { name: 'Persist (No Limit)' }))
    expect(bulkMutate).toHaveBeenCalledWith({
      operation: 'REMOVE_TTL',
      keys: ['session:1'],
    })

    await user.click(screen.getByRole('button', { name: 'Persist (No Limit)' }))

    await user.click(screen.getByRole('button', { name: 'Delete Key' }))
    await user.click(screen.getByRole('button', { name: 'Cancel' }))

    await user.click(screen.getByRole('button', { name: 'Delete Key' }))
    await user.click(screen.getByRole('button', { name: 'Delete' }))
    expect(onDeleted).not.toHaveBeenCalled()

    await user.click(screen.getByRole('button', { name: 'Delete Key' }))
    await user.click(screen.getByRole('button', { name: 'Delete' }))
    expect(onDeleted).toHaveBeenCalledTimes(1)
  })

  it('givenTruncatedStringKeyWithNoTtl_whenLoadFullValueClicked_thenRequestsForceTrue', async () => {
    const user = userEvent.setup()
    vi.mocked(useStringKeyDetail).mockReturnValue({
      data: {
        key: 'big:1',
        type: 'string',
        ttl: -1,
        size: 2_000_000,
        memoryUsageBytes: 2_100_000,
        encoding: 'utf8',
        valueTruncated: true,
        value: null,
      },
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useStringKeyDetail>)

    const { rerender } = render(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'big:1', type: 'string', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={vi.fn()}
      />,
    )

    await user.click(screen.getByRole('button', { name: 'Load Full Value' }))
    expect(useStringKeyDetail).toHaveBeenLastCalledWith(
      expect.objectContaining({
        keyName: 'big:1',
        force: true,
      }),
    )

    vi.mocked(useStringKeyDetail).mockReturnValue({
      data: {
        key: 'big:1',
        type: 'string',
        ttl: -1,
        size: 12,
        memoryUsageBytes: 64,
        encoding: 'utf8',
        valueTruncated: false,
        value: 'loaded-value',
      },
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useStringKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'big:1', type: 'string', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={vi.fn()}
      />,
    )

    const editor = screen.getByLabelText('String key value editor')
    await user.type(editor, '!')
    await user.click(screen.getByRole('button', { name: 'Save Value' }))
  })

  it('givenHashAndSetKeys_whenRenderedAndMutated_thenHandlesFilterUpsertDeleteAddRemoveAndErrorStates', async () => {
    const user = userEvent.setup()
    const onDeleted = vi.fn()
    const loadMoreHash = vi.fn()
    const loadMoreSet = vi.fn()
    const upsertMutate = vi.fn().mockResolvedValueOnce({}).mockRejectedValueOnce(new Error('fail'))
    const deleteFieldMutate = vi
      .fn()
      .mockResolvedValueOnce({})
      .mockRejectedValueOnce(new Error('fail'))
    const addMemberMutate = vi
      .fn()
      .mockResolvedValueOnce({})
      .mockRejectedValueOnce(new Error('fail'))
    const removeMemberMutate = vi
      .fn()
      .mockResolvedValueOnce({})
      .mockRejectedValueOnce(new Error('fail'))

    vi.mocked(useStringKeyDetail).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useStringKeyDetail>)

    vi.mocked(useCollectionKeyMutations).mockReturnValue(
      createMockCollectionMutations({
        upsertHashField: { mutateAsync: upsertMutate, isPending: false },
        deleteHashField: { mutateAsync: deleteFieldMutate, isPending: false },
        addSetMembers: { mutateAsync: addMemberMutate, isPending: false },
        removeSetMember: { mutateAsync: removeMemberMutate, isPending: false },
      }),
    )

    vi.mocked(useHashKeyDetail).mockReturnValue({
      entries: [{ field: 'name', value: 'Alice' }],
      fieldCount: 1,
      memoryUsageBytes: 128,
      ttl: -1,
      hasMore: true,
      isLoading: false,
      isFetchingNextPage: false,
      isError: false,
      loadMore: loadMoreHash,
    } as unknown as ReturnType<typeof useHashKeyDetail>)

    const { rerender } = render(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'user:1:profile', type: 'hash', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )

    await user.type(screen.getByLabelText('Filter hash fields'), 'name')
    await user.click(screen.getByRole('button', { name: 'Filter' }))

    await user.type(screen.getByLabelText('Hash field name'), 'email')
    await user.type(screen.getByLabelText('Hash field value'), 'a@b.com')
    await user.click(screen.getByRole('button', { name: 'Save Field' }))
    expect(upsertMutate).toHaveBeenCalledWith({ field: 'email', value: 'a@b.com' })

    await user.type(screen.getByLabelText('Hash field name'), 'email')
    await user.click(screen.getByRole('button', { name: 'Save Field' }))

    await user.click(screen.getByRole('button', { name: 'Delete field name' }))
    await user.click(screen.getByRole('button', { name: 'Delete field name' }))
    expect(deleteFieldMutate).toHaveBeenCalledWith('name')

    await user.click(screen.getByRole('button', { name: 'Load More Fields' }))
    expect(loadMoreHash).toHaveBeenCalledTimes(1)

    const refetchHash = vi.fn()
    vi.mocked(useHashKeyDetail).mockReturnValue({
      entries: [],
      fieldCount: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: true,
      error: new ApiError('Hash timeout', 503),
      refetch: refetchHash,
      loadMore: loadMoreHash,
    } as unknown as ReturnType<typeof useHashKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'user:2:profile', type: 'hash', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(screen.getByRole('alert')).toHaveTextContent('Hash timeout')
    await user.click(screen.getByRole('button', { name: 'Retry' }))
    expect(refetchHash).toHaveBeenCalledTimes(1)
    expect(onDeleted).not.toHaveBeenCalledWith('user:2:profile')

    vi.mocked(useHashKeyDetail).mockReturnValue({
      entries: [],
      fieldCount: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: true,
      error: new ApiError('Key not found', 404),
      refetch: refetchHash,
      loadMore: loadMoreHash,
    } as unknown as ReturnType<typeof useHashKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'user:2:profile', type: 'hash', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(onDeleted).toHaveBeenCalledWith('user:2:profile')

    vi.mocked(useSetKeyDetail).mockReturnValue({
      members: ['ADMIN'],
      size: 1,
      memoryUsageBytes: 96,
      ttl: -1,
      hasMore: true,
      isLoading: false,
      isFetchingNextPage: false,
      isError: false,
      loadMore: loadMoreSet,
    } as unknown as ReturnType<typeof useSetKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'user:1:roles', type: 'set', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )

    await user.type(screen.getByLabelText('Filter set members'), 'ADM')
    await user.click(screen.getByRole('button', { name: 'Filter' }))

    await user.type(screen.getByLabelText('New set member'), 'USER')
    await user.click(screen.getByRole('button', { name: 'Add Member' }))
    expect(addMemberMutate).toHaveBeenCalledWith({ members: ['USER'] })

    await user.type(screen.getByLabelText('New set member'), 'USER')
    await user.click(screen.getByRole('button', { name: 'Add Member' }))

    await user.click(screen.getByRole('button', { name: 'Remove member ADMIN' }))
    await user.click(screen.getByRole('button', { name: 'Remove member ADMIN' }))
    expect(removeMemberMutate).toHaveBeenCalledWith('ADMIN')

    await user.click(screen.getByRole('button', { name: 'Load More Members' }))
    expect(loadMoreSet).toHaveBeenCalledTimes(1)

    const refetchSet = vi.fn()
    vi.mocked(useSetKeyDetail).mockReturnValue({
      members: [],
      size: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: true,
      error: new ApiError('Set timeout', 503),
      refetch: refetchSet,
      loadMore: loadMoreSet,
    } as unknown as ReturnType<typeof useSetKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'user:2:roles', type: 'set', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(screen.getByRole('alert')).toHaveTextContent('Set timeout')
    await user.click(screen.getByRole('button', { name: 'Retry' }))
    expect(refetchSet).toHaveBeenCalledTimes(1)
    expect(onDeleted).not.toHaveBeenCalledWith('user:2:roles')

    vi.mocked(useSetKeyDetail).mockReturnValue({
      members: [],
      size: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: true,
      error: new ApiError('Key not found', 404),
      refetch: refetchSet,
      loadMore: loadMoreSet,
    } as unknown as ReturnType<typeof useSetKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'user:2:roles', type: 'set', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(onDeleted).toHaveBeenCalledWith('user:2:roles')
  })

  it('givenListAndZSetKeys_whenRenderedAndMutated_thenHandlesPushUpdateRemoveUpsertAndErrorStates', async () => {
    const user = userEvent.setup()
    const onDeleted = vi.fn()
    const loadMoreList = vi.fn()
    const loadMoreZSet = vi.fn()
    const pushMutate = vi.fn().mockResolvedValueOnce({}).mockRejectedValueOnce(new Error('fail'))
    const updateListMutate = vi
      .fn()
      .mockResolvedValueOnce({})
      .mockRejectedValueOnce(new Error('fail'))
    const removeListMutate = vi
      .fn()
      .mockResolvedValueOnce({})
      .mockRejectedValueOnce(new Error('fail'))
    const upsertZSetMutate = vi
      .fn()
      .mockResolvedValueOnce({})
      .mockRejectedValueOnce(new Error('fail'))
    const removeZSetMutate = vi
      .fn()
      .mockResolvedValueOnce({})
      .mockRejectedValueOnce(new Error('fail'))

    vi.mocked(useStringKeyDetail).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useStringKeyDetail>)

    vi.mocked(useOrderedKeyMutations).mockReturnValue(
      createMockOrderedMutations({
        pushListElements: { mutateAsync: pushMutate, isPending: false },
        updateListElement: { mutateAsync: updateListMutate, isPending: false },
        removeListElement: { mutateAsync: removeListMutate, isPending: false },
        upsertZSetMember: { mutateAsync: upsertZSetMutate, isPending: false },
        removeZSetMember: { mutateAsync: removeZSetMutate, isPending: false },
      }),
    )

    vi.mocked(useListKeyDetail).mockReturnValue({
      elements: [{ index: 0, value: 'job-0' }],
      length: 1,
      memoryUsageBytes: 128,
      ttl: -1,
      hasMore: true,
      isLoading: false,
      isFetchingNextPage: false,
      isError: false,
      loadMore: loadMoreList,
    } as unknown as ReturnType<typeof useListKeyDetail>)

    const { rerender } = render(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'jobs:pending', type: 'list', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )

    await user.type(screen.getByLabelText('New list element value'), 'job-1')
    await user.click(screen.getByRole('button', { name: 'Push Element' }))
    expect(pushMutate).toHaveBeenCalledWith({ position: 'TAIL', values: ['job-1'] })

    await user.type(screen.getByLabelText('New list element value'), 'job-2')
    await user.click(screen.getByRole('button', { name: 'Push Element' }))

    await user.click(screen.getByRole('button', { name: 'Edit element at index 0' }))
    const editInput = screen.getByLabelText('Edit value at index 0')
    await user.clear(editInput)
    await user.type(editInput, 'job-0-updated')
    await user.click(screen.getByRole('button', { name: 'Save index 0' }))
    expect(updateListMutate).toHaveBeenCalledWith({ index: 0, value: 'job-0-updated' })

    await user.click(screen.getByRole('button', { name: 'Edit element at index 0' }))
    await user.click(screen.getByRole('button', { name: 'Save index 0' }))

    await user.click(screen.getByRole('button', { name: 'Remove element at index 0' }))
    await user.click(screen.getByRole('button', { name: 'Remove element at index 0' }))
    expect(removeListMutate).toHaveBeenCalledWith('job-0')

    await user.click(screen.getByRole('button', { name: 'Load More Elements' }))
    expect(loadMoreList).toHaveBeenCalledTimes(1)

    const refetchList = vi.fn()
    vi.mocked(useListKeyDetail).mockReturnValue({
      elements: [],
      length: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: true,
      error: new ApiError('List timeout', 503),
      refetch: refetchList,
      loadMore: loadMoreList,
    } as unknown as ReturnType<typeof useListKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'jobs:missing', type: 'list', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(screen.getByRole('alert')).toHaveTextContent('List timeout')
    await user.click(screen.getByRole('button', { name: 'Retry' }))
    expect(refetchList).toHaveBeenCalledTimes(1)
    expect(onDeleted).not.toHaveBeenCalledWith('jobs:missing')

    vi.mocked(useListKeyDetail).mockReturnValue({
      elements: [],
      length: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: true,
      error: new ApiError('Key not found', 404),
      refetch: refetchList,
      loadMore: loadMoreList,
    } as unknown as ReturnType<typeof useListKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'jobs:missing', type: 'list', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(onDeleted).toHaveBeenCalledWith('jobs:missing')

    vi.mocked(useZSetKeyDetail).mockReturnValue({
      members: [{ member: 'alice', score: 10 }],
      size: 1,
      memoryUsageBytes: 160,
      ttl: -1,
      hasMore: true,
      isLoading: false,
      isFetchingNextPage: false,
      isError: false,
      loadMore: loadMoreZSet,
    } as unknown as ReturnType<typeof useZSetKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'leaderboard:global', type: 'zset', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )

    await user.type(screen.getByLabelText('Filter sorted set members'), 'a*')
    await user.click(screen.getByRole('button', { name: 'Filter' }))

    await user.type(screen.getByLabelText('Sorted set member'), 'bob')
    const scoreInput = screen.getByLabelText('Sorted set score')
    await user.clear(scoreInput)
    await user.type(scoreInput, '20')
    await user.click(screen.getByRole('button', { name: 'Save Member' }))
    expect(upsertZSetMutate).toHaveBeenCalledWith({ member: 'bob', score: 20 })

    await user.type(screen.getByLabelText('Sorted set member'), 'bob')
    await user.click(screen.getByRole('button', { name: 'Save Member' }))

    await user.click(screen.getByRole('button', { name: 'Remove member alice' }))
    await user.click(screen.getByRole('button', { name: 'Remove member alice' }))
    expect(removeZSetMutate).toHaveBeenCalledWith('alice')

    await user.click(screen.getByRole('button', { name: 'Load More Members' }))
    expect(loadMoreZSet).toHaveBeenCalledTimes(1)

    const refetchZSet = vi.fn()
    vi.mocked(useZSetKeyDetail).mockReturnValue({
      members: [],
      size: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: true,
      error: new ApiError('ZSet timeout', 503),
      refetch: refetchZSet,
      loadMore: loadMoreZSet,
    } as unknown as ReturnType<typeof useZSetKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'leaderboard:missing', type: 'zset', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(screen.getByRole('alert')).toHaveTextContent('ZSet timeout')
    await user.click(screen.getByRole('button', { name: 'Retry' }))
    expect(refetchZSet).toHaveBeenCalledTimes(1)
    expect(onDeleted).not.toHaveBeenCalledWith('leaderboard:missing')

    vi.mocked(useZSetKeyDetail).mockReturnValue({
      members: [],
      size: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: true,
      error: new ApiError('Key not found', 404),
      refetch: refetchZSet,
      loadMore: loadMoreZSet,
    } as unknown as ReturnType<typeof useZSetKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'leaderboard:missing', type: 'zset', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(onDeleted).toHaveBeenCalledWith('leaderboard:missing')
  })

  it('givenStreamKey_whenRenderedAndMutated_thenHandlesRangeAddDeleteLoadMoreAndErrorStates', async () => {
    const user = userEvent.setup()
    const onDeleted = vi.fn()
    const loadMoreStream = vi.fn()
    const addEntryMutate = vi
      .fn()
      .mockResolvedValueOnce({ key: 'events:orders', entryId: '1700000000005-0' })
      .mockRejectedValueOnce(new Error('fail'))
    const deleteEntryMutate = vi
      .fn()
      .mockResolvedValueOnce(undefined)
      .mockRejectedValueOnce(new Error('fail'))

    vi.mocked(useStringKeyDetail).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useStringKeyDetail>)

    vi.mocked(useStreamKeyMutations).mockReturnValue(
      createMockStreamMutations({
        addStreamEntry: { mutateAsync: addEntryMutate, isPending: false },
        deleteStreamEntry: { mutateAsync: deleteEntryMutate, isPending: false },
      }),
    )

    vi.mocked(useStreamKeyDetail).mockReturnValue({
      entries: [{ id: '1700000000001-0', fields: { orderId: '101' } }],
      length: 1,
      memoryUsageBytes: 256,
      ttl: -1,
      hasMore: true,
      isLoading: false,
      isFetchingNextPage: false,
      isError: false,
      loadMore: loadMoreStream,
    } as unknown as ReturnType<typeof useStreamKeyDetail>)

    const { rerender } = render(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'events:orders', type: 'stream', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )

    const startInput = screen.getByLabelText('Stream range start ID')
    await user.clear(startInput)
    await user.type(startInput, '1700000000000-0')
    await user.click(screen.getByRole('button', { name: 'Apply Range' }))

    await user.type(screen.getByLabelText('Stream field name'), 'orderId')
    await user.type(screen.getByLabelText('Stream field value'), '102')
    await user.click(screen.getByRole('button', { name: 'Add Entry' }))
    expect(addEntryMutate).toHaveBeenCalledWith({
      id: '*',
      fields: { orderId: '102' },
    })

    await user.type(screen.getByLabelText('Stream field name'), 'orderId')
    await user.click(screen.getByRole('button', { name: 'Add Entry' }))

    await user.click(screen.getByRole('button', { name: 'Delete entry 1700000000001-0' }))
    await user.click(screen.getByRole('button', { name: 'Delete entry 1700000000001-0' }))
    expect(deleteEntryMutate).toHaveBeenCalledWith('1700000000001-0')

    await user.click(screen.getByRole('button', { name: 'Load More Entries' }))
    expect(loadMoreStream).toHaveBeenCalledTimes(1)

    const refetchStream = vi.fn()
    vi.mocked(useStreamKeyDetail).mockReturnValue({
      entries: [],
      length: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: true,
      error: new ApiError('Stream timeout', 503),
      refetch: refetchStream,
      loadMore: loadMoreStream,
    } as unknown as ReturnType<typeof useStreamKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'events:missing', type: 'stream', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(screen.getByRole('alert')).toHaveTextContent('Stream timeout')
    await user.click(screen.getByRole('button', { name: 'Retry' }))
    expect(refetchStream).toHaveBeenCalledTimes(1)
    expect(onDeleted).not.toHaveBeenCalledWith('events:missing')

    vi.mocked(useStreamKeyDetail).mockReturnValue({
      entries: [],
      length: 0,
      memoryUsageBytes: 0,
      ttl: -1,
      hasMore: false,
      isLoading: false,
      isFetchingNextPage: false,
      isError: true,
      error: new ApiError('Key not found', 404),
      refetch: refetchStream,
      loadMore: loadMoreStream,
    } as unknown as ReturnType<typeof useStreamKeyDetail>)
    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'events:missing', type: 'stream', ttl: -1 }}
        readOnly={false}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(onDeleted).toHaveBeenCalledWith('events:missing')
  })
})
