import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { isClickOutsideDialog, syncDialogOpenState } from '@/lib/dialog'
import { ConfirmDialog } from './ConfirmDialog'

describe('ConfirmDialog', () => {
  it('given open is false, when rendered, then the dialog is not visible', () => {
    render(
      <ConfirmDialog
        open={false}
        title="Delete key"
        message="Are you sure?"
        onConfirm={vi.fn()}
        onCancel={vi.fn()}
      />,
    )

    expect(screen.getByText('Delete key')).not.toBeVisible()
  })

  it('given open is true, when rendered, then shows the title, message, and default labels', () => {
    render(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )

    expect(screen.getByText('Delete key')).toBeVisible()
    expect(screen.getByText('Are you sure?')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Confirm' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Cancel' })).toBeInTheDocument()
  })

  it('given custom labels, when rendered, then uses them instead of the defaults', () => {
    render(
      <ConfirmDialog
        open
        title="Delete key"
        message="Are you sure?"
        confirmLabel="Delete"
        cancelLabel="Keep"
        onConfirm={vi.fn()}
        onCancel={vi.fn()}
      />,
    )

    expect(screen.getByRole('button', { name: 'Delete' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Keep' })).toBeInTheDocument()
  })

  it('given the confirm button, when clicked, then calls onConfirm', async () => {
    const user = userEvent.setup()
    const onConfirm = vi.fn()

    render(<ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={onConfirm} onCancel={vi.fn()} />)
    await user.click(screen.getByRole('button', { name: 'Confirm' }))

    expect(onConfirm).toHaveBeenCalledOnce()
  })

  it('given the cancel button, when clicked, then calls onCancel', async () => {
    const user = userEvent.setup()
    const onCancel = vi.fn()

    render(<ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={onCancel} />)
    await user.click(screen.getByRole('button', { name: 'Cancel' }))

    expect(onCancel).toHaveBeenCalledOnce()
  })

  it('given the dialog is closed, when open becomes true, then calls showModal', () => {
    const { rerender } = render(
      <ConfirmDialog open={false} title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )

    rerender(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )

    expect(screen.getByText('Delete key')).toBeVisible()
  })

  it('given the dialog is open, when open becomes false, then calls close', () => {
    const { rerender } = render(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )

    rerender(
      <ConfirmDialog open={false} title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )

    expect(screen.getByText('Delete key')).not.toBeVisible()
  })

  it('given the dialog, when rendered, then links its title and message via aria-labelledby/describedby', () => {
    const { container } = render(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )
    const dialog = container.querySelector('dialog') as HTMLDialogElement

    const labelledBy = dialog.getAttribute('aria-labelledby')
    const describedBy = dialog.getAttribute('aria-describedby')

    expect(document.getElementById(labelledBy ?? '')).toHaveTextContent('Delete key')
    expect(document.getElementById(describedBy ?? '')).toHaveTextContent('Are you sure?')
  })

  it('given a click inside the dialog box, when clicked, then does not call onCancel', () => {
    const onCancel = vi.fn()
    const { container } = render(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={onCancel} />,
    )
    const dialog = container.querySelector('dialog') as HTMLDialogElement

    fireEvent.click(dialog, { clientX: 0, clientY: 0 })

    expect(onCancel).not.toHaveBeenCalled()
  })

  it('given a click outside the dialog box (backdrop), when clicked, then calls onCancel', () => {
    const onCancel = vi.fn()
    const { container } = render(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={onCancel} />,
    )
    const dialog = container.querySelector('dialog') as HTMLDialogElement

    fireEvent.click(dialog, { clientX: 500, clientY: 500 })

    expect(onCancel).toHaveBeenCalledOnce()
  })
})

describe('isClickOutsideDialog', () => {
  it('given a null dialog element, when called, then returns false', () => {
    expect(isClickOutsideDialog(null, 0, 0)).toBe(false)
  })
})

describe('syncDialogOpenState', () => {
  it('given a null dialog element, when called, then does nothing', () => {
    expect(() => syncDialogOpenState(null, true)).not.toThrow()
  })
})
