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
    expect(toast).toHaveClass('border-emerald-200')
  })

  it('givenQueuedInfoToast_whenRendered_thenShowsInfoBorderStyle', () => {
    useUiStore.getState().addToast('Switched instance', 'info')

    render(<ToastContainer />)

    const toast = screen.getByText('Switched instance').closest('[role]')
    expect(toast).toHaveAttribute('role', 'status')
    expect(toast).toHaveClass('border-blue-200')
  })

  it('givenQueuedErrorToast_whenRendered_thenUsesAssertiveAlertRole', () => {
    useUiStore.getState().addToast('Connection failed', 'error')

    render(<ToastContainer />)

    const toast = screen.getByText('Connection failed').closest('[role]')
    expect(toast).toHaveAttribute('role', 'alert')
    expect(toast).toHaveAttribute('aria-live', 'assertive')
    expect(toast).toHaveClass('border-red-200')
  })

  it('givenToastWithUnmappedVariant_whenRendered_thenFallsBackToInfoStyle', () => {
    useUiStore.getState().addToast('Unknown state', 'unmapped' as never)

    render(<ToastContainer />)

    const toast = screen.getByText('Unknown state').closest('[role]')
    expect(toast).toHaveClass('border-blue-200')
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
