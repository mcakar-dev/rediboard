import { act, renderHook } from '@testing-library/react'
import { beforeEach, describe, expect, it } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { useTheme } from './useTheme'

describe('useTheme', () => {
  beforeEach(() => {
    useUiStore.setState({ theme: 'light' })
    document.documentElement.classList.remove('dark')
  })

  it('givenLightTheme_whenRendered_thenDoesNotAddDarkClass', () => {
    renderHook(() => useTheme())

    expect(document.documentElement.classList.contains('dark')).toBe(false)
  })

  it('givenDarkTheme_whenRendered_thenAddsDarkClassToDocument', () => {
    useUiStore.setState({ theme: 'dark' })

    renderHook(() => useTheme())

    expect(document.documentElement.classList.contains('dark')).toBe(true)
  })

  it('givenThemeHook_whenToggleThemeInvoked_thenDelegatesToStore', () => {
    const { result } = renderHook(() => useTheme())

    act(() => {
      result.current.toggleTheme()
    })

    expect(useUiStore.getState().theme).toBe('dark')
  })
})
