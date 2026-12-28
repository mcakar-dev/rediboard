import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { LoadingState } from './LoadingState'

describe('LoadingState', () => {
  it('givenMessage_whenRendered_thenShowsAccessibleStatusSpinnerAndMessage', () => {
    render(<LoadingState message="Loading instances…" className="py-4" />)

    const status = screen.getByRole('status')
    expect(status).toHaveTextContent('Loading instances…')
    expect(status).toHaveAttribute('aria-live', 'polite')
    expect(status).toHaveClass('py-4')
  })
})
