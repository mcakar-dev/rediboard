import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { CreateKeyModal } from './CreateKeyModal'

describe('CreateKeyModal', () => {
  it('givenEmptyKeyOrInvalidTtl_whenSubmitted_thenShowsValidationErrorsAndDoesNotCallOnCreate', async () => {
    const user = userEvent.setup()
    const onCreate = vi.fn()
    const onClose = vi.fn()

    render(<CreateKeyModal open={true} onClose={onClose} onCreate={onCreate} />)

    await user.click(screen.getByRole('button', { name: 'Create Key' }))
    expect(screen.getByRole('alert')).toHaveTextContent('Key name is required.')
    expect(onCreate).not.toHaveBeenCalled()

    await user.type(screen.getByLabelText('Key Name'), 'session:101')
    await user.type(screen.getByLabelText('TTL in seconds (optional)'), '0')
    await user.click(screen.getByRole('button', { name: 'Create Key' }))
    expect(screen.getByRole('alert')).toHaveTextContent(
      'TTL must be a positive integer in seconds.',
    )

    await user.clear(screen.getByLabelText('TTL in seconds (optional)'))
    await user.type(screen.getByLabelText('TTL in seconds (optional)'), '120')
    await user.type(screen.getByLabelText('Value'), 'token-xyz')
    await user.click(screen.getByRole('button', { name: 'Create Key' }))

    expect(onCreate).toHaveBeenCalledWith({
      key: 'session:101',
      value: 'token-xyz',
      ttl: 120,
    })
  })

  it('givenOutsideBackdropClickOrCancel_whenTriggered_thenCallsOnClose', async () => {
    const user = userEvent.setup()
    const onClose = vi.fn()
    const onCreate = vi.fn()

    const { rerender } = render(
      <CreateKeyModal open={true} onClose={onClose} onCreate={onCreate} />,
    )

    await user.type(screen.getByLabelText('Key Name'), 'plain:key')
    await user.click(screen.getByRole('button', { name: 'Create Key' }))
    expect(onCreate).toHaveBeenCalledWith({
      key: 'plain:key',
      value: '',
      ttl: undefined,
    })

    const dialog = screen.getByRole('dialog')
    vi.spyOn(dialog, 'getBoundingClientRect').mockReturnValue({
      top: 100,
      left: 100,
      width: 200,
      height: 200,
      bottom: 300,
      right: 300,
      x: 100,
      y: 100,
      toJSON: () => ({}),
    })

    fireEvent.click(dialog, { clientX: 0, clientY: 0, detail: 0 })
    fireEvent.click(screen.getByText('Create String Key'), { detail: 1 })
    expect(onClose).not.toHaveBeenCalled()

    fireEvent.click(dialog, { clientX: 10, clientY: 10, detail: 1 })
    expect(onClose).toHaveBeenCalledTimes(1)

    fireEvent(dialog, new Event('cancel', { cancelable: true }))
    expect(onClose).toHaveBeenCalledTimes(2)

    rerender(<CreateKeyModal open={false} onClose={onClose} onCreate={onCreate} />)
  })
})
