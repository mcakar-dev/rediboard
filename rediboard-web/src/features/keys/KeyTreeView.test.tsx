import { createRef } from 'react'
import { act, fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { KeySummary } from '@/api/types'
import { KeyTreeView, TREE_VIRTUALIZATION_THRESHOLD } from './KeyTreeView'

const SAMPLE_KEYS: KeySummary[] = [
  { key: 'user:101:profile', type: 'hash', ttl: 3600 },
  { key: 'user:101:sessions', type: 'set', ttl: -1 },
  { key: 'user:avatar', type: 'string', ttl: 120 },
  { key: 'status', type: 'string', ttl: 30 },
]

describe('KeyTreeView', () => {
  afterEach(() => {
    vi.useRealTimers()
  })
  it('givenHierarchicAndFlatKeys_whenRendered_thenDisplaysExpandedFoldersAndLeafItems', () => {
    render(<KeyTreeView keys={SAMPLE_KEYS} />)

    expect(screen.getByRole('tree', { name: 'Key namespace tree' })).toBeInTheDocument()
    const userFolderButton = screen.getByRole('button', { name: /user3 keys/i })
    const userFolderItem = userFolderButton.closest('[role="treeitem"]')
    expect(userFolderItem).toHaveAttribute('aria-expanded', 'true')
    expect(userFolderItem).toHaveStyle({ paddingLeft: '' })

    const subFolderItem = screen.getByRole('button', { name: /1012 keys/i }).closest('[role="treeitem"]')
    expect(subFolderItem).toHaveStyle({ paddingLeft: '16px' })

    expect(screen.getByRole('button', { name: 'status' }).closest('[role="treeitem"]')).toHaveStyle({
      paddingLeft: '',
    })
    expect(
      screen.getByRole('button', { name: 'user:avatar' }).closest('[role="treeitem"]'),
    ).toHaveStyle({ paddingLeft: '28px' })
    expect(
      screen.getByRole('button', { name: 'user:101:profile' }).closest('[role="treeitem"]'),
    ).toHaveStyle({ paddingLeft: '44px' })

    expect(screen.getByText('user:101:profile')).toBeInTheDocument()
    expect(screen.getByText('user:101:sessions')).toBeInTheDocument()
    expect(screen.getByText('status')).toBeInTheDocument()
    expect(screen.getByText('3600s')).toBeInTheDocument()
    expect(screen.getByText('No Limit')).toBeInTheDocument()
  })

  it('givenExpandedNamespaceFolder_whenClickedTwice_thenCollapsesAndReExpandsChildren', async () => {
    const user = userEvent.setup()
    render(<KeyTreeView keys={SAMPLE_KEYS} />)

    const userFolderButton = screen.getByRole('button', { name: /user3 keys/i })
    const userTreeItem = userFolderButton.closest('[role="treeitem"]')
    await user.click(userFolderButton)

    expect(userTreeItem).toHaveAttribute('aria-expanded', 'false')
    expect(screen.queryByText('user:101:profile')).not.toBeInTheDocument()

    await user.click(userFolderButton)

    expect(userTreeItem).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByText('user:101:profile')).toBeInTheDocument()
  })

  it('givenLeafKeyItem_whenClicked_thenInvokesOnSelectKeyCallback', async () => {
    const user = userEvent.setup()
    const onSelectKey = vi.fn()
    render(<KeyTreeView keys={SAMPLE_KEYS} activeKeyName="status" onSelectKey={onSelectKey} />)

    const statusButton = screen.getByRole('button', { name: 'status' })
    expect(statusButton.closest('[role="treeitem"]')).toHaveAttribute('aria-selected', 'true')
    expect(
      screen.getByRole('button', { name: 'user:avatar' }).closest('[role="treeitem"]'),
    ).toHaveAttribute('aria-selected', 'false')

    await user.click(statusButton)

    expect(onSelectKey).toHaveBeenCalledWith({ key: 'status', type: 'string', ttl: 30 })
  })

  it('givenLargeTree_whenScrolled_thenVirtualizesVisibleItemsWithSpacers', () => {
    vi.useFakeTimers()
    const largeKeys: KeySummary[] = Array.from(
      { length: TREE_VIRTUALIZATION_THRESHOLD + 60 },
      (_, idx) => ({
        key: `bulk:item:${idx}`,
        type: 'string',
        ttl: -1,
      }),
    )
    const containerRef = createRef<HTMLDivElement>()

    render(
      <div ref={containerRef} style={{ height: '330px', overflow: 'auto' }}>
        <KeyTreeView keys={largeKeys} scrollContainerRef={containerRef} />
      </div>,
    )

    expect(screen.getByTestId('tree-bottom-spacer')).toBeInTheDocument()
    expect(screen.queryByTestId('tree-top-spacer')).not.toBeInTheDocument()

    Object.defineProperty(containerRef.current!, 'clientHeight', {
      configurable: true,
      value: 330,
    })
    Object.defineProperty(containerRef.current!, 'scrollTop', {
      configurable: true,
      writable: true,
      value: 3_000,
    })
    fireEvent.scroll(containerRef.current!)
    act(() => {
      vi.advanceTimersByTime(20)
    })

    expect(screen.getByTestId('tree-top-spacer')).toBeInTheDocument()
  })
})
