import { act, renderHook } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { useClipboardCopy } from './useClipboardCopy'

describe('useClipboardCopy', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('givenClipboardSucceeds_whenCopyCalled_thenWritesTextAndAddsInfoToast', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined)
    Object.defineProperty(navigator, 'clipboard', {
      value: { writeText },
      configurable: true,
    })

    const { result } = renderHook(() => useClipboardCopy())

    await act(async () => {
      await result.current('hello', 'Copied!', 'Failed!')
    })

    expect(writeText).toHaveBeenCalledWith('hello')
    expect(useUiStore.getState().toasts).toEqual([
      expect.objectContaining({ message: 'Copied!', variant: 'info' }),
    ])
  })

  it('givenClipboardFails_whenCopyCalled_thenAddsErrorToast', async () => {
    const writeText = vi.fn().mockRejectedValue(new Error('Denied'))
    Object.defineProperty(navigator, 'clipboard', {
      value: { writeText },
      configurable: true,
    })

    const { result } = renderHook(() => useClipboardCopy())

    await act(async () => {
      await result.current('hello', 'Copied!', 'Failed!')
    })

    expect(useUiStore.getState().toasts).toEqual([
      expect.objectContaining({ message: 'Failed!', variant: 'error' }),
    ])
  })
})
