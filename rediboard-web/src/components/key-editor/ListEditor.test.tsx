import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { ListEditor } from './ListEditor'

describe('ListEditor', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
    vi.clearAllMocks()
  })

  it('givenListElements_whenPushEditCancelSaveCopyRemoveAndLoadMore_thenTriggersCallbacksAndClipboard', async () => {
    const user = userEvent.setup()
    const onPushElement = vi.fn()
    const onUpdateElement = vi.fn()
    const onRemoveElement = vi.fn()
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
      <ListEditor
        elements={[
          { index: 0, value: 'job-0' },
          { index: 1, value: 'job-1' },
        ]}
        length={3}
        memoryUsageBytes={128}
        hasMore={true}
        isLoading={false}
        isFetchingNextPage={false}
        isMutating={false}
        readOnly={false}
        onPushElement={onPushElement}
        onUpdateElement={onUpdateElement}
        onRemoveElement={onRemoveElement}
        onLoadMore={onLoadMore}
      />,
    )

    expect(screen.getByText('Length: 3')).toBeInTheDocument()
    expect(screen.getByText('Memory: 128 B')).toBeInTheDocument()
    expect(screen.getByText('Loaded: 2 of 3')).toBeInTheDocument()

    fireEvent.submit(screen.getByRole('form', { name: 'Push list element form' }))
    expect(onPushElement).not.toHaveBeenCalled()

    await user.selectOptions(screen.getByLabelText('List push position'), 'HEAD')
    await user.type(screen.getByLabelText('New list element value'), 'job-head')
    await user.click(screen.getByRole('button', { name: 'Push Element' }))
    expect(onPushElement).toHaveBeenCalledWith('HEAD', 'job-head')
    expect(screen.getByLabelText('New list element value')).toHaveValue('')

    await user.selectOptions(screen.getByLabelText('List push position'), 'TAIL')
    await user.type(screen.getByLabelText('New list element value'), 'job-tail')
    await user.click(screen.getByRole('button', { name: 'Push Element' }))
    expect(onPushElement).toHaveBeenCalledWith('TAIL', 'job-tail')

    await user.click(screen.getByRole('button', { name: 'Edit element at index 0' }))
    const editInput = screen.getByLabelText('Edit value at index 0')
    expect(editInput).toHaveValue('job-0')
    await user.click(screen.getByRole('button', { name: 'Cancel editing index 0' }))
    expect(screen.queryByLabelText('Edit value at index 0')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Edit element at index 0' }))
    const editInputAgain = screen.getByLabelText('Edit value at index 0')
    await user.clear(editInputAgain)
    await user.type(editInputAgain, 'job-0-updated')
    await user.click(screen.getByRole('button', { name: 'Save index 0' }))
    expect(onUpdateElement).toHaveBeenCalledWith(0, 'job-0-updated')

    await user.click(screen.getByRole('button', { name: 'Expand element at index 0' }))
    expect(screen.getByRole('region', { name: 'Inspect #0' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Collapse element at index 0' }))
    expect(screen.queryByRole('region', { name: 'Inspect #0' })).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Copy element at index 0' }))
    expect(writeText).toHaveBeenCalledWith('job-0')
    expect(useUiStore.getState().toasts[0]?.message).toBe('Copied list element to clipboard')

    await user.click(screen.getByRole('button', { name: 'Copy element at index 1' }))
    expect(useUiStore.getState().toasts[1]?.message).toBe('Failed to copy element to clipboard')

    await user.click(screen.getByRole('button', { name: 'Remove element at index 1' }))
    expect(onRemoveElement).toHaveBeenCalledWith('job-1')

    await user.click(screen.getByRole('button', { name: 'Load More Elements' }))
    expect(onLoadMore).toHaveBeenCalledTimes(1)
  })

  it('givenLoadingEmptyReadOnlyAndFetchingNextStates_whenRendered_thenHidesMutationControls', () => {
    const { rerender } = render(
      <ListEditor
        elements={[]}
        length={0}
        memoryUsageBytes={0}
        hasMore={false}
        isLoading={true}
        isFetchingNextPage={false}
        isMutating={false}
        readOnly={true}
        onPushElement={vi.fn()}
        onUpdateElement={vi.fn()}
        onRemoveElement={vi.fn()}
        onLoadMore={vi.fn()}
      />,
    )
    expect(screen.getByText('Loading list elements…')).toBeInTheDocument()
    expect(screen.queryByRole('form', { name: 'Push list element form' })).not.toBeInTheDocument()

    rerender(
      <ListEditor
        elements={[]}
        length={0}
        memoryUsageBytes={0}
        hasMore={true}
        isLoading={false}
        isFetchingNextPage={true}
        isMutating={false}
        readOnly={true}
        onPushElement={vi.fn()}
        onUpdateElement={vi.fn()}
        onRemoveElement={vi.fn()}
        onLoadMore={vi.fn()}
      />,
    )
    expect(screen.getByText('No elements in this list.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Loading more elements…' })).toBeDisabled()
  })
})
