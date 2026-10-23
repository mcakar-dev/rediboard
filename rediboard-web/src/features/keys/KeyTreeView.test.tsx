import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import type { KeySummary } from '@/api/types'
import { KeyTreeView } from './KeyTreeView'

const SAMPLE_KEYS: KeySummary[] = [
  { key: 'user:101:profile', type: 'hash', ttl: 3600 },
  { key: 'user:101:sessions', type: 'set', ttl: -1 },
  { key: 'status', type: 'string', ttl: 30 },
]

describe('KeyTreeView', () => {
  it('givenHierarchicAndFlatKeys_whenRendered_thenDisplaysExpandedFoldersAndLeafItems', () => {
    render(<KeyTreeView keys={SAMPLE_KEYS} />)

    expect(screen.getByRole('tree', { name: 'Key namespace tree' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /user/i })).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByText('user:101:profile')).toBeInTheDocument()
    expect(screen.getByText('user:101:sessions')).toBeInTheDocument()
    expect(screen.getByText('status')).toBeInTheDocument()
    expect(screen.getByText('3600s')).toBeInTheDocument()
    expect(screen.getByText('No Limit')).toBeInTheDocument()
  })

  it('givenExpandedNamespaceFolder_whenClickedTwice_thenCollapsesAndReExpandsChildren', async () => {
    const user = userEvent.setup()
    render(<KeyTreeView keys={SAMPLE_KEYS} />)

    const userFolderButton = screen.getByRole('button', { name: /user/i })
    await user.click(userFolderButton)

    expect(userFolderButton).toHaveAttribute('aria-expanded', 'false')
    expect(screen.queryByText('user:101:profile')).not.toBeInTheDocument()

    await user.click(userFolderButton)

    expect(userFolderButton).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByText('user:101:profile')).toBeInTheDocument()
  })
})
