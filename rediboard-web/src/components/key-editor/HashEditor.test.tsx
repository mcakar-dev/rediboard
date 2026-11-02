import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { HashEditor } from './HashEditor'

describe('HashEditor', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
    vi.clearAllMocks()
  })

  it('givenHashEntries_whenFilterUpsertEditCopyDeleteAndLoadMore_thenTriggersCallbacksAndClipboard', async () => {
    const user = userEvent.setup()
    const onApplyPattern = vi.fn()
    const onUpsertField = vi.fn()
    const onDeleteField = vi.fn()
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
      <HashEditor
        entries={[
          { field: 'name', value: 'Alice' },
          { field: 'role', value: 'ADMIN' },
        ]}
        fieldCount={2}
        memoryUsageBytes={256}
        hasMore={true}
        isLoading={false}
        isFetchingNextPage={false}
        isMutating={false}
        readOnly={false}
        onApplyPattern={onApplyPattern}
        onUpsertField={onUpsertField}
        onDeleteField={onDeleteField}
        onLoadMore={onLoadMore}
      />,
    )

    expect(screen.getByText('Fields: 2')).toBeInTheDocument()
    expect(screen.getByText('Memory: 256 B')).toBeInTheDocument()

    const filterInput = screen.getByLabelText('Filter hash fields')
    await user.clear(filterInput)
    await user.click(screen.getByRole('button', { name: 'Filter' }))
    expect(onApplyPattern).toHaveBeenCalledWith('*')

    await user.type(filterInput, 'name*')
    await user.click(screen.getByRole('button', { name: 'Filter' }))
    expect(onApplyPattern).toHaveBeenCalledWith('name*')

    fireEvent.submit(screen.getByRole('form', { name: 'Upsert hash field form' }))
    expect(onUpsertField).not.toHaveBeenCalled()

    await user.click(screen.getByRole('button', { name: 'Edit field name' }))
    expect(screen.getByLabelText('Hash field name')).toHaveValue('name')
    expect(screen.getByLabelText('Hash field value')).toHaveValue('Alice')

    const valueInput = screen.getByLabelText('Hash field value')
    await user.clear(valueInput)
    await user.type(valueInput, 'Alice Updated')
    await user.click(screen.getByRole('button', { name: 'Save Field' }))
    expect(onUpsertField).toHaveBeenCalledWith('name', 'Alice Updated')
    expect(screen.getByLabelText('Hash field name')).toHaveValue('')

    await user.click(screen.getByRole('button', { name: 'Expand field name' }))
    expect(screen.getByRole('region', { name: 'Inspect name' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Collapse field name' }))
    expect(screen.queryByRole('region', { name: 'Inspect name' })).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Copy field name' }))
    expect(writeText).toHaveBeenCalledWith('Alice')
    expect(useUiStore.getState().toasts[0]?.message).toBe('Copied field value to clipboard')

    await user.click(screen.getByRole('button', { name: 'Copy field role' }))
    expect(useUiStore.getState().toasts[1]?.message).toBe('Failed to copy value to clipboard')

    await user.click(screen.getByRole('button', { name: 'Delete field role' }))
    expect(onDeleteField).toHaveBeenCalledWith('role')

    await user.click(screen.getByRole('button', { name: 'Load More Fields' }))
    expect(onLoadMore).toHaveBeenCalledTimes(1)
  })

  it('givenLoadingEmptyReadOnlyAndFetchingNextStates_whenRendered_thenHidesMutationControls', () => {
    const { rerender } = render(
      <HashEditor
        entries={[]}
        fieldCount={0}
        memoryUsageBytes={0}
        hasMore={false}
        isLoading={true}
        isFetchingNextPage={false}
        isMutating={false}
        readOnly={true}
        onApplyPattern={vi.fn()}
        onUpsertField={vi.fn()}
        onDeleteField={vi.fn()}
        onLoadMore={vi.fn()}
      />,
    )
    expect(screen.getByText('Loading hash fields…')).toBeInTheDocument()
    expect(screen.queryByRole('form', { name: 'Upsert hash field form' })).not.toBeInTheDocument()

    rerender(
      <HashEditor
        entries={[]}
        fieldCount={0}
        memoryUsageBytes={0}
        hasMore={true}
        isLoading={false}
        isFetchingNextPage={true}
        isMutating={false}
        readOnly={true}
        onApplyPattern={vi.fn()}
        onUpsertField={vi.fn()}
        onDeleteField={vi.fn()}
        onLoadMore={vi.fn()}
      />,
    )
    expect(screen.getByText('No hash fields match the filter.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Loading more fields…' })).toBeDisabled()
  })
})
