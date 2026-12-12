import { StrictMode } from 'react'
import { renderHook } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api/client'
import { useUiStore } from '@/stores/uiStore'
import { useMissingKeyGuard } from './useMissingKeyGuard'

describe('useMissingKeyGuard', () => {
  beforeEach(() => {
    useUiStore.setState({ toasts: [] })
  })

  it('given404ApiErrorInStrictMode_whenGuardRunsAndRecovers_thenDeduplicatesToastAndResetsAfterRecovery', () => {
    const firstOnMissing = vi.fn()
    const secondOnMissing = vi.fn()
    const error = new ApiError('Not found', 404, 'KEY_NOT_FOUND')

    const { result, rerender } = renderHook(
      ({
        isError,
        keyName,
        onMissing,
      }: {
        isError: boolean
        keyName: string
        onMissing: (k: string) => void
      }) => useMissingKeyGuard(isError, error, keyName, onMissing),
      {
        initialProps: { isError: true, keyName: 'user:1', onMissing: firstOnMissing },
        wrapper: StrictMode,
      },
    )

    expect(result.current).toBe(true)
    expect(firstOnMissing).toHaveBeenCalledTimes(1)
    expect(firstOnMissing).toHaveBeenCalledWith('user:1')
    expect(useUiStore.getState().toasts).toEqual([
      expect.objectContaining({ message: 'Key "user:1" no longer exists', variant: 'error' }),
    ])

    rerender({ isError: false, keyName: 'user:1', onMissing: secondOnMissing })
    rerender({ isError: true, keyName: 'user:1', onMissing: secondOnMissing })
    expect(secondOnMissing).toHaveBeenCalledTimes(1)
    expect(useUiStore.getState().toasts).toHaveLength(2)
  })

  it('givenNon404Error_whenGuardRuns_thenReturnsFalseWithoutSideEffects', () => {
    const onMissing = vi.fn()
    const error = new ApiError('Server error', 500, 'INTERNAL_ERROR')

    const { result } = renderHook(() => useMissingKeyGuard(true, error, 'user:1', onMissing))

    expect(result.current).toBe(false)
    expect(onMissing).not.toHaveBeenCalled()
    expect(useUiStore.getState().toasts).toHaveLength(0)
  })
})
