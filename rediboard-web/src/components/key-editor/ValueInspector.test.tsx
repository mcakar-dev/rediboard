import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { ValueInspector } from './ValueInspector'

describe('ValueInspector', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
    vi.clearAllMocks()
  })

  it('givenValidAndInvalidJson_whenFormatMinifyAndCopyClicked_thenUpdatesDisplayShowsErrorsAndCopies', async () => {
    const user = userEvent.setup()
    const writeText = vi
      .fn()
      .mockResolvedValueOnce(undefined)
      .mockRejectedValueOnce(new Error('denied'))
    Object.defineProperty(navigator, 'clipboard', {
      value: { writeText },
      configurable: true,
    })

    const { rerender } = render(<ValueInspector label="#0" value='{"id":1,"name":"job"}' />)

    const pre = screen.getByLabelText('Inspected value for #0')
    expect(pre).toHaveTextContent('{"id":1,"name":"job"}')

    await user.click(screen.getByRole('button', { name: 'Format JSON for #0' }))
    expect(pre.textContent).toBe('{\n  "id": 1,\n  "name": "job"\n}')

    await user.click(screen.getByRole('button', { name: 'Minify JSON for #0' }))
    expect(pre.textContent).toBe('{"id":1,"name":"job"}')

    await user.click(screen.getByRole('button', { name: 'Copy inspected #0' }))
    expect(writeText).toHaveBeenCalledWith('{"id":1,"name":"job"}')
    expect(useUiStore.getState().toasts[0]?.message).toBe('Copied inspected value to clipboard')

    await user.click(screen.getByRole('button', { name: 'Copy inspected #0' }))
    expect(useUiStore.getState().toasts[1]?.message).toBe('Failed to copy value to clipboard')

    rerender(<ValueInspector label="#0" value="plain-text" />)
    expect(pre.textContent).toBe('plain-text')

    await user.click(screen.getByRole('button', { name: 'Format JSON for #0' }))
    expect(screen.getByRole('alert')).toHaveTextContent('Invalid JSON payload')

    await user.click(screen.getByRole('button', { name: 'Minify JSON for #0' }))
    expect(screen.getByRole('alert')).toHaveTextContent('Invalid JSON payload')

    rerender(<ValueInspector label="#0" value='{"id":2}' />)
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(pre.textContent).toBe('{"id":2}')
  })
})
