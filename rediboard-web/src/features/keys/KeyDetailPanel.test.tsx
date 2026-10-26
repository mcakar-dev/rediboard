import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useKeyMutations, useStringKeyDetail } from '@/hooks/useStringKey'
import { useUiStore } from '@/stores/uiStore'
import { KeyDetailPanel } from './KeyDetailPanel'

vi.mock('@/hooks/useStringKey', () => ({
  useStringKeyDetail: vi.fn(),
  useKeyMutations: vi.fn(),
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

describe('KeyDetailPanel', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
    vi.clearAllMocks()
    vi.mocked(useKeyMutations).mockReturnValue(createMockMutations())
  })

  it('givenLoadingErrorAndNonStringKey_whenRendered_thenDisplaysCorrespondingStatesAndClosesOnError', () => {
    const onDeleted = vi.fn()
    vi.mocked(useStringKeyDetail).mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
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
    expect(useUiStore.getState().toasts[0]?.message).toBe(
      'Key "session:1" no longer exists or failed to load',
    )

    rerender(
      <KeyDetailPanel
        instanceId="local-redis"
        database={0}
        selectedKey={{ key: 'user:1:profile', type: 'hash', ttl: -1 }}
        readOnly={true}
        onClose={vi.fn()}
        onDeleted={onDeleted}
      />,
    )
    expect(
      screen.getByText("Value editor for 'hash' keys will be available in upcoming stories."),
    ).toBeInTheDocument()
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
      payload: { value: 'hello!', ttl: 60 },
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
})
