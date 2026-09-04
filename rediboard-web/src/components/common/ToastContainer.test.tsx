import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { ToastContainer } from './ToastContainer'

describe('ToastContainer', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
  })

  it('given no toasts, when rendered, then shows nothing', () => {
    render(<ToastContainer />)

    expect(screen.queryByRole('status')).not.toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('given a queued success toast, when rendered, then shows its message with a polite status role', () => {
    useUiStore.getState().addToast('Instance connected', 'success')

    render(<ToastContainer />)

    const toast = screen.getByText('Instance connected').closest('[role]')
    expect(toast).toHaveAttribute('role', 'status')
    expect(toast).toHaveAttribute('aria-live', 'polite')
  })

  it('given a queued error toast, when rendered, then uses an assertive alert role', () => {
    useUiStore.getState().addToast('Connection failed', 'error')

    render(<ToastContainer />)

    const toast = screen.getByText('Connection failed').closest('[role]')
    expect(toast).toHaveAttribute('role', 'alert')
    expect(toast).toHaveAttribute('aria-live', 'assertive')
  })

  it('given a toast with an unmapped variant, when rendered, then falls back to the info style', () => {
    useUiStore.getState().addToast('Unknown state', 'unmapped' as never)

    render(<ToastContainer />)

    const toast = screen.getByText('Unknown state').closest('[class]')
    expect(toast).toHaveClass('bg-blue-600')
  })

  it('given a toast, when its dismiss button is clicked, then removes it from the store', async () => {
    const user = userEvent.setup()
    useUiStore.getState().addToast('Instance connected')

    render(<ToastContainer />)
    await user.click(screen.getByRole('button', { name: 'Dismiss notification' }))

    expect(useUiStore.getState().toasts).toHaveLength(0)
  })

  it('given a toast, when the auto-dismiss timeout elapses, then removes it from the store', () => {
    vi.useFakeTimers()
    useUiStore.getState().addToast('Instance connected')

    render(<ToastContainer />)
    vi.advanceTimersByTime(5000)

    expect(useUiStore.getState().toasts).toHaveLength(0)
    vi.useRealTimers()
  })
})

