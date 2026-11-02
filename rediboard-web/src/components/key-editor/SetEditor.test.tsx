import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { SetEditor } from './SetEditor'

describe('SetEditor', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
    vi.clearAllMocks()
  })

  it('givenSetMembers_whenFilterAddCopyRemoveAndLoadMore_thenTriggersCallbacksAndClipboard', async () => {
    const user = userEvent.setup()
    const onApplyPattern = vi.fn()
    const onAddMember = vi.fn()
    const onRemoveMember = vi.fn()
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
      <SetEditor
        members={['ADMIN', 'USER']}
        size={2}
        memoryUsageBytes={192}
        hasMore={true}
        isLoading={false}
        isFetchingNextPage={false}
        isMutating={false}
        readOnly={false}
        onApplyPattern={onApplyPattern}
        onAddMember={onAddMember}
        onRemoveMember={onRemoveMember}
        onLoadMore={onLoadMore}
      />,
    )

    expect(screen.getByText('Members: 2')).toBeInTheDocument()
    expect(screen.getByText('Memory: 192 B')).toBeInTheDocument()

    const filterInput = screen.getByLabelText('Filter set members')
    await user.clear(filterInput)
    await user.click(screen.getByRole('button', { name: 'Filter' }))
    expect(onApplyPattern).toHaveBeenCalledWith('*')

    await user.type(filterInput, 'ADM*')
    await user.click(screen.getByRole('button', { name: 'Filter' }))
    expect(onApplyPattern).toHaveBeenCalledWith('ADM*')

    fireEvent.submit(screen.getByRole('form', { name: 'Add set member form' }))
    expect(onAddMember).not.toHaveBeenCalled()

    const memberInput = screen.getByLabelText('New set member')
    await user.type(memberInput, '  OPERATOR  ')
    await user.click(screen.getByRole('button', { name: 'Add Member' }))
    expect(onAddMember).toHaveBeenCalledWith('OPERATOR')
    expect(memberInput).toHaveValue('')

    await user.click(screen.getByRole('button', { name: 'Expand member ADMIN' }))
    expect(screen.getByRole('region', { name: 'Inspect ADMIN' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Collapse member ADMIN' }))
    expect(screen.queryByRole('region', { name: 'Inspect ADMIN' })).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Copy member ADMIN' }))
    expect(writeText).toHaveBeenCalledWith('ADMIN')
    expect(useUiStore.getState().toasts[0]?.message).toBe('Copied member to clipboard')

    await user.click(screen.getByRole('button', { name: 'Copy member USER' }))
    expect(useUiStore.getState().toasts[1]?.message).toBe('Failed to copy member to clipboard')

    await user.click(screen.getByRole('button', { name: 'Remove member USER' }))
    expect(onRemoveMember).toHaveBeenCalledWith('USER')

    await user.click(screen.getByRole('button', { name: 'Load More Members' }))
    expect(onLoadMore).toHaveBeenCalledTimes(1)
  })

  it('givenLoadingEmptyReadOnlyAndFetchingNextStates_whenRendered_thenHidesMutationControls', () => {
    const { rerender } = render(
      <SetEditor
        members={[]}
        size={0}
        memoryUsageBytes={0}
        hasMore={false}
        isLoading={true}
        isFetchingNextPage={false}
        isMutating={false}
        readOnly={true}
        onApplyPattern={vi.fn()}
        onAddMember={vi.fn()}
        onRemoveMember={vi.fn()}
        onLoadMore={vi.fn()}
      />,
    )
    expect(screen.getByText('Loading set members…')).toBeInTheDocument()
    expect(screen.queryByRole('form', { name: 'Add set member form' })).not.toBeInTheDocument()

    rerender(
      <SetEditor
        members={[]}
        size={0}
        memoryUsageBytes={0}
        hasMore={true}
        isLoading={false}
        isFetchingNextPage={true}
        isMutating={false}
        readOnly={true}
        onApplyPattern={vi.fn()}
        onAddMember={vi.fn()}
        onRemoveMember={vi.fn()}
        onLoadMore={vi.fn()}
      />,
    )
    expect(screen.getByText('No set members match the filter.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Loading more members…' })).toBeDisabled()
  })
})
