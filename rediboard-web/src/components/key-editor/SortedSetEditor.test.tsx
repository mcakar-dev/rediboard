import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { SortedSetEditor } from './SortedSetEditor'

describe('SortedSetEditor', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
    vi.clearAllMocks()
  })

  it('givenZSetMembers_whenFilterUpsertEditCopyRemoveAndLoadMore_thenTriggersCallbacksAndClipboard', async () => {
    const user = userEvent.setup()
    const onApplyPattern = vi.fn()
    const onUpsertMember = vi.fn()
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
      <SortedSetEditor
        members={[
          { member: 'alice', score: 10.5 },
          { member: 'bob', score: 25 },
        ]}
        size={2}
        memoryUsageBytes={160}
        hasMore={true}
        isLoading={false}
        isFetchingNextPage={false}
        isMutating={false}
        readOnly={false}
        onApplyPattern={onApplyPattern}
        onUpsertMember={onUpsertMember}
        onRemoveMember={onRemoveMember}
        onLoadMore={onLoadMore}
      />,
    )

    expect(screen.getByText('Members: 2')).toBeInTheDocument()
    expect(screen.getByText('Memory: 160 B')).toBeInTheDocument()

    const filterInput = screen.getByLabelText('Filter sorted set members')
    await user.clear(filterInput)
    await user.click(screen.getByRole('button', { name: 'Filter' }))
    expect(onApplyPattern).toHaveBeenCalledWith('*')

    await user.type(filterInput, 'a*')
    await user.click(screen.getByRole('button', { name: 'Filter' }))
    expect(onApplyPattern).toHaveBeenCalledWith('a*')

    fireEvent.submit(screen.getByRole('form', { name: 'Upsert sorted set member form' }))
    expect(onUpsertMember).not.toHaveBeenCalled()

    await user.click(screen.getByRole('button', { name: 'Edit score for alice' }))
    expect(screen.getByLabelText('Sorted set member')).toHaveValue('alice')
    expect(screen.getByLabelText('Sorted set score')).toHaveValue(10.5)

    const scoreInput = screen.getByLabelText('Sorted set score')
    await user.clear(scoreInput)
    await user.type(scoreInput, '42.5')
    await user.click(screen.getByRole('button', { name: 'Save Member' }))
    expect(onUpsertMember).toHaveBeenCalledWith('alice', 42.5)
    expect(screen.getByLabelText('Sorted set member')).toHaveValue('')

    await user.click(screen.getByRole('button', { name: 'Expand member alice' }))
    expect(screen.getByRole('region', { name: 'Inspect alice' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Collapse member alice' }))
    expect(screen.queryByRole('region', { name: 'Inspect alice' })).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Copy member alice' }))
    expect(writeText).toHaveBeenCalledWith('alice')
    expect(useUiStore.getState().toasts[0]?.message).toBe('Copied sorted set member to clipboard')

    await user.click(screen.getByRole('button', { name: 'Copy member bob' }))
    expect(useUiStore.getState().toasts[1]?.message).toBe('Failed to copy member to clipboard')

    await user.click(screen.getByRole('button', { name: 'Remove member bob' }))
    expect(onRemoveMember).toHaveBeenCalledWith('bob')

    await user.click(screen.getByRole('button', { name: 'Load More Members' }))
    expect(onLoadMore).toHaveBeenCalledTimes(1)
  })

  it('givenLoadingEmptyReadOnlyAndFetchingNextStates_whenRendered_thenHidesMutationControls', () => {
    const { rerender } = render(
      <SortedSetEditor
        members={[]}
        size={0}
        memoryUsageBytes={0}
        hasMore={false}
        isLoading={true}
        isFetchingNextPage={false}
        isMutating={false}
        readOnly={true}
        onApplyPattern={vi.fn()}
        onUpsertMember={vi.fn()}
        onRemoveMember={vi.fn()}
        onLoadMore={vi.fn()}
      />,
    )
    expect(screen.getByText('Loading sorted set members…')).toBeInTheDocument()
    expect(
      screen.queryByRole('form', { name: 'Upsert sorted set member form' }),
    ).not.toBeInTheDocument()

    rerender(
      <SortedSetEditor
        members={[]}
        size={0}
        memoryUsageBytes={0}
        hasMore={true}
        isLoading={false}
        isFetchingNextPage={true}
        isMutating={false}
        readOnly={true}
        onApplyPattern={vi.fn()}
        onUpsertMember={vi.fn()}
        onRemoveMember={vi.fn()}
        onLoadMore={vi.fn()}
      />,
    )
    expect(screen.getByText('No sorted set members match the filter.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Loading more members…' })).toBeDisabled()
  })
})
