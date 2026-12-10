import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ErrorBoundary } from './ErrorBoundary'

function Thrower({ shouldThrow, message }: { shouldThrow: boolean; message: string }) {
  if (shouldThrow) {
    throw new Error(message)
  }
  return <div>Recovered content</div>
}

describe('ErrorBoundary', () => {
  beforeEach(() => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('givenHealthyChild_whenRendered_thenRendersChildrenDirectly', () => {
    render(
      <ErrorBoundary>
        <Thrower shouldThrow={false} message="unused" />
      </ErrorBoundary>,
    )

    expect(screen.getByText('Recovered content')).toBeInTheDocument()
  })

  it('givenThrowingChild_whenRenderedAndReset_thenDisplaysFallbackAndRecovers', async () => {
    const user = userEvent.setup()
    let shouldThrow = true

    function ToggleThrower() {
      if (shouldThrow) {
        throw new Error('Render crash')
      }
      return <div>Recovered content</div>
    }

    render(
      <ErrorBoundary fallbackTitle="Panel failed">
        <ToggleThrower />
      </ErrorBoundary>,
    )

    const alert = screen.getByRole('alert')
    expect(alert).toHaveTextContent('Panel failed')
    expect(alert).toHaveTextContent('Render crash')

    shouldThrow = false
    await user.click(screen.getByRole('button', { name: 'Try Again' }))

    expect(screen.getByText('Recovered content')).toBeInTheDocument()
  })

  it('givenErrorWithoutMessageAndDefaultTitle_whenThrown_thenShowsDefaultFallbackText', () => {
    render(
      <ErrorBoundary>
        <Thrower shouldThrow message="" />
      </ErrorBoundary>,
    )

    const alert = screen.getByRole('alert')
    expect(alert).toHaveTextContent('Something went wrong')
    expect(alert).toHaveTextContent('An unexpected rendering error occurred.')
  })
})
