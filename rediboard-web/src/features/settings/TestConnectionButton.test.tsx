import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import { TestConnectionButton } from './TestConnectionButton'

const SAMPLE_INSTANCE: InstanceSummary = {
  id: 'local-redis',
  name: 'Local Redis',
  host: 'localhost',
  port: 6379,
  status: 'CONNECTED',
  mode: 'STANDALONE',
  readOnly: false,
}

describe('TestConnectionButton', () => {
  it('givenReadyButton_whenRendered_thenDisplaysTestConnectionLabel', () => {
    render(<TestConnectionButton instance={SAMPLE_INSTANCE} onTestConnection={vi.fn()} />)

    const button = screen.getByRole('button', { name: 'Test connection for Local Redis' })
    expect(button).toBeInTheDocument()
    expect(button).toHaveTextContent('Test Connection')
    expect(button).not.toBeDisabled()
  })

  it('givenReadyButton_whenClicked_thenDisablesButtonShowsTestingAndRestoresWhenResolved', async () => {
    const user = userEvent.setup()
    let resolveAction!: () => void
    const onTestConnection = vi.fn().mockImplementation(
      () =>
        new Promise<void>((resolve) => {
          resolveAction = resolve
        }),
    )

    render(<TestConnectionButton instance={SAMPLE_INSTANCE} onTestConnection={onTestConnection} />)
    const button = screen.getByRole('button', { name: 'Test connection for Local Redis' })

    await user.click(button)

    expect(onTestConnection).toHaveBeenCalledTimes(1)
    expect(onTestConnection).toHaveBeenCalledWith(SAMPLE_INSTANCE)
    expect(button).toBeDisabled()
    expect(button).toHaveTextContent('Testing…')

    await act(async () => {
      resolveAction()
    })

    expect(button).not.toBeDisabled()
    expect(button).toHaveTextContent('Test Connection')
  })

  it('givenFailingAction_whenRejected_thenRestoresActiveButtonState', async () => {
    const user = userEvent.setup()
    const onTestConnection = vi.fn().mockRejectedValue(new Error('Connection failure'))

    render(<TestConnectionButton instance={SAMPLE_INSTANCE} onTestConnection={onTestConnection} />)
    const button = screen.getByRole('button', { name: 'Test connection for Local Redis' })

    await user.click(button)

    expect(onTestConnection).toHaveBeenCalledTimes(1)
    expect(button).not.toBeDisabled()
    expect(button).toHaveTextContent('Test Connection')
  })
})
