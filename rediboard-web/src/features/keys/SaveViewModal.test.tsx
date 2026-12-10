import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { SaveViewModal } from './SaveViewModal'

describe('SaveViewModal', () => {
  it('givenBlankOrValidViewName_whenSubmittedOrDismissed_thenValidatesAndInvokesCallbacks', async () => {
    const user = userEvent.setup()
    const onClose = vi.fn()
    const onSave = vi.fn()

    render(
      <SaveViewModal
        open
        instanceId="local-redis"
        database={2}
        pattern="session:*"
        excludePattern="*:expired"
        type="string"
        onClose={onClose}
        onSave={onSave}
      />,
    )

    expect(screen.getByText('Instance: local-redis · DB2')).toBeInTheDocument()
    expect(screen.getByText('Include: session:*')).toBeInTheDocument()
    expect(screen.getByText('Exclude: *:expired')).toBeInTheDocument()
    expect(screen.getByText('Type: string')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Save View' }))
    expect(screen.getByRole('alert')).toHaveTextContent('View name is required.')
    expect(onSave).not.toHaveBeenCalled()

    await user.type(screen.getByLabelText('View Name'), '  Active Sessions  ')
    await user.click(screen.getByRole('button', { name: 'Save View' }))
    expect(onSave).toHaveBeenCalledWith('Active Sessions')

    const dialog = screen.getByRole('dialog')
    vi.spyOn(dialog, 'getBoundingClientRect').mockReturnValue({
      left: 100,
      right: 200,
      top: 100,
      bottom: 200,
      width: 100,
      height: 100,
      x: 100,
      y: 100,
      toJSON: () => ({}),
    })

    fireEvent.click(dialog, { clientX: 0, clientY: 0, detail: 0 })
    fireEvent.click(screen.getByText('Save Filter View'), { detail: 1 })
    expect(onClose).not.toHaveBeenCalled()

    fireEvent.click(dialog, { clientX: 10, clientY: 10, detail: 1 })
    expect(onClose).toHaveBeenCalledTimes(1)

    fireEvent(dialog, new Event('cancel', { cancelable: true }))
    expect(onClose).toHaveBeenCalledTimes(2)
  })
})
