import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { StringEditor } from './StringEditor'

describe('StringEditor', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
    vi.restoreAllMocks()
  })

  it('givenTruncatedValue_whenRendered_thenShowsWarningAndCallsOnLoadFullValue', async () => {
    const user = userEvent.setup()
    const onLoadFullValue = vi.fn()

    render(
      <StringEditor
        keyName="big:key"
        value={null}
        valueTruncated={true}
        sizeBytes={2_097_152}
        memoryUsageBytes={2_200_000}
        readOnly={false}
        isSaving={false}
        onSave={vi.fn()}
        onLoadFullValue={onLoadFullValue}
      />,
    )

    expect(
      screen.getByText(/Value exceeds 1 MB safety threshold \(2\.00 MB\)/i),
    ).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Load Full Value' }))
    expect(onLoadFullValue).toHaveBeenCalledTimes(1)
  })

  it('givenValidJsonAndInvalidJson_whenFormatAndMinifyClicked_thenFormatsOrShowsError', async () => {
    const user = userEvent.setup()
    const onSave = vi.fn()

    render(
      <StringEditor
        keyName="user:1"
        value='{"a":1,"b":2}'
        valueTruncated={false}
        sizeBytes={13}
        memoryUsageBytes={64}
        readOnly={false}
        isSaving={false}
        onSave={onSave}
        onLoadFullValue={vi.fn()}
      />,
    )

    const textarea = screen.getByLabelText('String key value editor')
    await user.click(screen.getByRole('button', { name: 'Format JSON' }))
    expect(textarea).toHaveValue('{\n  "a": 1,\n  "b": 2\n}')

    await user.click(screen.getByRole('button', { name: 'Minify JSON' }))
    expect(textarea).toHaveValue('{"a":1,"b":2}')

    await user.clear(textarea)
    await user.type(textarea, 'not-json')
    await user.click(screen.getByRole('button', { name: 'Format JSON' }))
    expect(screen.getByRole('alert')).toHaveTextContent('Invalid JSON payload')

    await user.click(screen.getByRole('button', { name: 'Minify JSON' }))
    expect(screen.getByRole('alert')).toHaveTextContent('Invalid JSON payload')

    await user.type(textarea, '!')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Save Value' }))
    expect(onSave).toHaveBeenCalledWith('not-json!')
  })

  it('givenClipboardSuccessAndFailure_whenCopyClicked_thenDispatchesToast', async () => {
    const user = userEvent.setup()
    const writeTextMock = vi
      .fn()
      .mockResolvedValueOnce(undefined)
      .mockRejectedValueOnce(new Error('Denied'))
    Object.defineProperty(navigator, 'clipboard', {
      value: { writeText: writeTextMock },
      configurable: true,
    })

    render(
      <StringEditor
        keyName="user:1"
        value="sample"
        valueTruncated={false}
        sizeBytes={6}
        memoryUsageBytes={48}
        readOnly={true}
        isSaving={true}
        onSave={vi.fn()}
        onLoadFullValue={vi.fn()}
      />,
    )

    expect(screen.queryByRole('button', { name: /Save/i })).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Copy' }))
    expect(useUiStore.getState().toasts[0]?.message).toBe('Copied key value to clipboard')

    await user.click(screen.getByRole('button', { name: 'Copy' }))
    expect(useUiStore.getState().toasts[1]?.message).toBe('Failed to copy value to clipboard')
  })

  it('givenIsSavingTrue_whenRenderedInWritableMode_thenShowsSavingLabel', () => {
    render(
      <StringEditor
        keyName="user:1"
        value="sample"
        valueTruncated={false}
        sizeBytes={6}
        memoryUsageBytes={48}
        readOnly={false}
        isSaving={true}
        onSave={vi.fn()}
        onLoadFullValue={vi.fn()}
      />,
    )

    expect(screen.getByRole('button', { name: 'Saving…' })).toBeDisabled()
  })
})
