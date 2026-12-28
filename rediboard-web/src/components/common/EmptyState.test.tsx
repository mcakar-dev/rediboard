import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { EmptyState } from './EmptyState'

describe('EmptyState', () => {
  it('givenTitleOnly_whenRendered_thenShowsTitleWithoutOptionalSections', () => {
    render(<EmptyState title="No items" />)

    expect(screen.getByRole('heading', { name: 'No items' })).toBeInTheDocument()
  })

  it('givenAllProps_whenRendered_thenShowsIconDescriptionAndAction', () => {
    render(
      <EmptyState
        icon={<span>icon</span>}
        title="No keys found"
        description="Try adjusting your pattern filter."
        action={<button type="button">Reset Filter</button>}
        className="mt-4"
      />,
    )

    expect(screen.getByRole('heading', { name: 'No keys found' })).toBeInTheDocument()
    expect(screen.getByText('Try adjusting your pattern filter.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Reset Filter' })).toBeInTheDocument()
  })
})
