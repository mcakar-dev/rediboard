import { renderHook } from '@testing-library/react'
import { beforeEach, describe, expect, it } from 'vitest'
import { useUiStore } from '@/stores/uiStore'
import { useTheme } from './useTheme'

describe('useTheme', () => {
  beforeEach(() => {
    useUiStore.setState({ theme: 'light' })
    document.documentElement.classList.remove('dark')
  })

  it('given light theme, when rendered, then does not add the dark class', () => {
    renderHook(() => useTheme())

    expect(document.documentElement.classList.contains('dark')).toBe(false)
  })

  it('given dark theme, when rendered, then adds the dark class to the document', () => {
    useUiStore.setState({ theme: 'dark' })

    renderHook(() => useTheme())

    expect(document.documentElement.classList.contains('dark')).toBe(true)
  })

  it('given the hook, when toggleTheme is invoked, then it delegates to the store', () => {
    const { result } = renderHook(() => useTheme())

    result.current.toggleTheme()

    expect(useUiStore.getState().theme).toBe('dark')
  })
})
