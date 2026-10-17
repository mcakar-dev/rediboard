import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { ToastContainer } from './ToastContainer'

describe('ToastContainer', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
  })

  it('givenNoToasts_whenRendered_thenShowsNothing', () => {
    render(<ToastContainer />)

    expect(screen.queryByRole('status')).not.toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('givenQueuedSuccessToast_whenRendered_thenShowsMessageWithPoliteStatusRole', () => {
    useUiStore.getState().addToast('Instance connected', 'success')

    render(<ToastContainer />)

    const toast = screen.getByText('Instance connected').closest('[role]')
    expect(toast).toHaveAttribute('role', 'status')
    expect(toast).toHaveAttribute('aria-live', 'polite')
  })

  it('givenQueuedErrorToast_whenRendered_thenUsesAssertiveAlertRole', () => {
    useUiStore.getState().addToast('Connection failed', 'error')

    render(<ToastContainer />)

    const toast = screen.getByText('Connection failed').closest('[role]')
    expect(toast).toHaveAttribute('role', 'alert')
    expect(toast).toHaveAttribute('aria-live', 'assertive')
  })

  it('givenToastWithUnmappedVariant_whenRendered_thenFallsBackToInfoStyle', () => {
    useUiStore.getState().addToast('Unknown state', 'unmapped' as never)

    render(<ToastContainer />)

    const toast = screen.getByText('Unknown state').closest('[class]')
    expect(toast).toHaveClass('bg-blue-600')
  })

  it('givenToast_whenDismissButtonClicked_thenRemovesFromStore', async () => {
    const user = userEvent.setup()
    useUiStore.getState().addToast('Instance connected')

    render(<ToastContainer />)
    await user.click(screen.getByRole('button', { name: 'Dismiss notification' }))

    expect(useUiStore.getState().toasts).toHaveLength(0)
  })

  it('givenToast_whenAutoDismissTimeoutElapses_thenRemovesFromStore', () => {
    vi.useFakeTimers()
    useUiStore.getState().addToast('Instance connected')

    render(<ToastContainer />)
    vi.advanceTimersByTime(5000)

    expect(useUiStore.getState().toasts).toHaveLength(0)
    vi.useRealTimers()
  })
})

