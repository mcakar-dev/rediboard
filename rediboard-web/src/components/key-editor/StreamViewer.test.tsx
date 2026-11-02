import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { StreamViewer } from './StreamViewer'

describe('StreamViewer', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
    vi.clearAllMocks()
  })

  it('givenStreamEntries_whenApplyRangeAddInspectCopyDeleteAndLoadMore_thenTriggersCallbacksAndClipboard', async () => {
    const user = userEvent.setup()
    const onApplyRange = vi.fn()
    const onAddEntry = vi.fn()
    const onDeleteEntry = vi.fn()
    const onLoadMore = vi.fn()
    const writeText = vi
      .fn()
      .mockResolvedValueOnce(undefined)
      .mockRejectedValueOnce(new Error('denied'))
    Object.defineProperty(navigator, 'clipboard', {
      value: { writeText },
      configurable: true,
    })

    render(
      <StreamViewer
        entries={[
          { id: '1700000000000-0', fields: { orderId: '101', status: 'CREATED' } },
          { id: '1700000001000', fields: { orderId: '102', status: 'PAID' } },
          { id: '0-1', fields: { orderId: '103' } },
          { id: '9999999999999999-0', fields: { orderId: '104' } },
          { id: 'custom-id', fields: { orderId: '105' } },
        ]}
        length={5}
        memoryUsageBytes={512}
        hasMore={true}
        isLoading={false}
        isFetchingNextPage={false}
        isMutating={false}
        readOnly={false}
        onApplyRange={onApplyRange}
        onAddEntry={onAddEntry}
        onDeleteEntry={onDeleteEntry}
        onLoadMore={onLoadMore}
      />,
    )

    expect(screen.getByText('Entries: 5')).toBeInTheDocument()
    expect(screen.getByText('Loaded: 5')).toBeInTheDocument()
    expect(screen.getByText('Memory: 512 B')).toBeInTheDocument()
    expect(screen.getByText('2023-11-14T22:13:20.000Z')).toBeInTheDocument()
    expect(screen.getByText('2023-11-14T22:13:21.000Z')).toBeInTheDocument()
    expect(screen.getAllByText('—')).toHaveLength(3)

    const startInput = screen.getByLabelText('Stream range start ID')
    const endInput = screen.getByLabelText('Stream range end ID')
    await user.clear(startInput)
    await user.clear(endInput)
    await user.click(screen.getByRole('button', { name: 'Apply Range' }))
    expect(onApplyRange).toHaveBeenCalledWith('-', '+')

    await user.type(startInput, '1700000000000-0')
    await user.type(endInput, '1700000009999-0')
    await user.click(screen.getByRole('button', { name: 'Apply Range' }))
    expect(onApplyRange).toHaveBeenCalledWith('1700000000000-0', '1700000009999-0')

    fireEvent.submit(screen.getByRole('form', { name: 'Add stream entry form' }))
    expect(onAddEntry).not.toHaveBeenCalled()

    const entryIdInput = screen.getByLabelText('Stream entry ID')
    await user.clear(entryIdInput)
    await user.type(screen.getByLabelText('Stream field name'), 'event')
    await user.type(screen.getByLabelText('Stream field value'), 'shipped')
    await user.click(screen.getByRole('button', { name: 'Add Entry' }))
    expect(onAddEntry).toHaveBeenCalledWith('*', { event: 'shipped' })
    expect(screen.getByLabelText('Stream field name')).toHaveValue('')

    await user.click(screen.getByRole('button', { name: 'Expand entry 1700000000000-0' }))
    expect(screen.getByText('orderId:')).toBeInTheDocument()
    expect(screen.getByText('CREATED')).toBeInTheDocument()
    expect(screen.getByRole('region', { name: 'Inspect 1700000000000-0' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Collapse entry 1700000000000-0' }))
    expect(screen.queryByText('orderId:')).not.toBeInTheDocument()
    expect(
      screen.queryByRole('region', { name: 'Inspect 1700000000000-0' }),
    ).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Copy entry 1700000000000-0' }))
    expect(writeText).toHaveBeenCalledTimes(1)
    expect(useUiStore.getState().toasts[0]?.message).toBe(
      'Copied stream entry 1700000000000-0 to clipboard',
    )

    await user.click(screen.getByRole('button', { name: 'Copy entry 1700000001000' }))
    expect(useUiStore.getState().toasts[1]?.message).toBe(
      'Failed to copy stream entry to clipboard',
    )

    await user.click(screen.getByRole('button', { name: 'Delete entry 1700000001000' }))
    expect(onDeleteEntry).toHaveBeenCalledWith('1700000001000')

    await user.click(screen.getByRole('button', { name: 'Load More Entries' }))
    expect(onLoadMore).toHaveBeenCalledTimes(1)
  })

  it('givenLoadingEmptyReadOnlyAndFetchingNextStates_whenRendered_thenHidesMutationControls', () => {
    const { rerender } = render(
      <StreamViewer
        entries={[]}
        length={0}
        memoryUsageBytes={0}
        hasMore={false}
        isLoading={true}
        isFetchingNextPage={false}
        isMutating={false}
        readOnly={true}
        onApplyRange={vi.fn()}
        onAddEntry={vi.fn()}
        onDeleteEntry={vi.fn()}
        onLoadMore={vi.fn()}
      />,
    )
    expect(screen.getByText('Loading stream entries…')).toBeInTheDocument()
    expect(screen.queryByRole('form', { name: 'Add stream entry form' })).not.toBeInTheDocument()

    rerender(
      <StreamViewer
        entries={[]}
        length={0}
        memoryUsageBytes={0}
        hasMore={true}
        isLoading={false}
        isFetchingNextPage={true}
        isMutating={false}
        readOnly={true}
        onApplyRange={vi.fn()}
        onAddEntry={vi.fn()}
        onDeleteEntry={vi.fn()}
        onLoadMore={vi.fn()}
      />,
    )
    expect(screen.getByText('No stream entries in the selected range.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Loading more entries…' })).toBeDisabled()
  })
})
