import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { isDialogBackdropClick, syncDialogOpenState } from '@/lib/dialog'
import { ConfirmDialog } from './ConfirmDialog'

describe('ConfirmDialog', () => {
  it('givenOpenIsFalse_whenRendered_thenDialogIsNotVisible', () => {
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

  it('givenOpenIsTrue_whenRendered_thenShowsTitleMessageAndDefaultLabels', () => {
    render(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )

    expect(screen.getByText('Delete key')).toBeVisible()
    expect(screen.getByText('Are you sure?')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Confirm' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Cancel' })).toBeInTheDocument()
  })

  it('givenCustomLabels_whenRendered_thenUsesThemInsteadOfDefaults', () => {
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

  it('givenConfirmButton_whenClicked_thenCallsOnConfirm', async () => {
    const user = userEvent.setup()
    const onConfirm = vi.fn()

    render(<ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={onConfirm} onCancel={vi.fn()} />)
    await user.click(screen.getByRole('button', { name: 'Confirm' }))

    expect(onConfirm).toHaveBeenCalledOnce()
  })

  it('givenCancelButton_whenClicked_thenCallsOnCancel', async () => {
    const user = userEvent.setup()
    const onCancel = vi.fn()

    render(<ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={onCancel} />)
    await user.click(screen.getByRole('button', { name: 'Cancel' }))

    expect(onCancel).toHaveBeenCalledOnce()
  })

  it('givenDialogIsClosed_whenOpenBecomesTrue_thenCallsShowModal', () => {
    const { rerender } = render(
      <ConfirmDialog open={false} title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )

    rerender(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )

    expect(screen.getByText('Delete key')).toBeVisible()
  })

  it('givenDialogIsOpen_whenOpenBecomesFalse_thenCallsClose', () => {
    const { rerender } = render(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )

    rerender(
      <ConfirmDialog open={false} title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )

    expect(screen.getByText('Delete key')).not.toBeVisible()
  })

  it('givenDialog_whenRendered_thenLinksTitleAndMessageViaAriaAttributes', () => {
    const { container } = render(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={vi.fn()} />,
    )
    const dialog = container.querySelector('dialog') as HTMLDialogElement

    const labelledBy = dialog.getAttribute('aria-labelledby')
    const describedBy = dialog.getAttribute('aria-describedby')

    expect(document.getElementById(labelledBy ?? '')).toHaveTextContent('Delete key')
    expect(document.getElementById(describedBy ?? '')).toHaveTextContent('Are you sure?')
  })

  it('givenClickInsideDialogBoxOrKeyboardClick_whenClicked_thenDoesNotCallOnCancel', () => {
    const onCancel = vi.fn()
    const { container } = render(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={onCancel} />,
    )
    const dialog = container.querySelector('dialog') as HTMLDialogElement
    vi.spyOn(dialog, 'getBoundingClientRect').mockReturnValue({
      top: 200,
      left: 200,
      width: 400,
      height: 300,
      bottom: 500,
      right: 600,
      x: 200,
      y: 200,
      toJSON: () => ({}),
    })

    fireEvent.click(dialog, { clientX: 0, clientY: 0, detail: 0 })
    fireEvent.click(screen.getByText('Delete key'), { detail: 1 })

    expect(onCancel).not.toHaveBeenCalled()
  })

  it('givenPointerBackdropClickOrCancelEvent_whenTriggered_thenCallsOnCancel', () => {
    const onCancel = vi.fn()
    const { container } = render(
      <ConfirmDialog open title="Delete key" message="Are you sure?" onConfirm={vi.fn()} onCancel={onCancel} />,
    )
    const dialog = container.querySelector('dialog') as HTMLDialogElement

    fireEvent.click(dialog, { clientX: 500, clientY: 500, detail: 1 })
    expect(onCancel).toHaveBeenCalledTimes(1)

    fireEvent(dialog, new Event('cancel', { cancelable: true }))
    expect(onCancel).toHaveBeenCalledTimes(2)
  })
})

describe('isDialogBackdropClick', () => {
  it('givenChildTargetOrZeroDetail_whenCalled_thenReturnsFalse', () => {
    const dialog = document.createElement('dialog')
    const child = document.createElement('div')
    expect(
      isDialogBackdropClick({
        target: child,
        currentTarget: dialog,
        detail: 1,
      } as unknown as React.MouseEvent<HTMLDialogElement>),
    ).toBe(false)
    expect(
      isDialogBackdropClick({
        target: dialog,
        currentTarget: dialog,
        detail: 0,
      } as unknown as React.MouseEvent<HTMLDialogElement>),
    ).toBe(false)
  })
})

describe('syncDialogOpenState', () => {
  it('givenNullDialogElement_whenCalled_thenDoesNothing', () => {
    expect(() => syncDialogOpenState(null, true)).not.toThrow()
  })
})
