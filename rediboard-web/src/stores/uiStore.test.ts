import { beforeEach, describe, expect, it, vi } from 'vitest'
import { THEME_STORAGE_KEY, loadStoredTheme, useUiStore } from './uiStore'

describe('loadStoredTheme', () => {
  beforeEach(() => {
    localStorage.clear()
  })

  it('given no stored theme, when loaded, then defaults to light', () => {
    expect(loadStoredTheme()).toBe('light')
  })

  it('given an unrecognized stored value, when loaded, then defaults to light', () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'sepia')

    expect(loadStoredTheme()).toBe('light')
  })

  it('given a stored dark theme, when loaded, then returns dark', () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'dark')

    expect(loadStoredTheme()).toBe('dark')
  })

  it('given localStorage access throws, when loaded, then defaults to light instead of crashing', () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('blocked', 'SecurityError')
    })

    expect(loadStoredTheme()).toBe('light')

    vi.restoreAllMocks()
  })
})

describe('useUiStore', () => {
  beforeEach(() => {
    localStorage.clear()
    useUiStore.setState({ theme: 'light', sidebarOpen: false, toasts: [] })
  })

  it('given light theme, when toggleTheme is called, then switches to dark and persists it', () => {
    useUiStore.getState().toggleTheme()

    expect(useUiStore.getState().theme).toBe('dark')
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark')
  })

  it('given dark theme, when toggleTheme is called, then switches back to light and persists it', () => {
    useUiStore.setState({ theme: 'dark' })

    useUiStore.getState().toggleTheme()

    expect(useUiStore.getState().theme).toBe('light')
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('light')
  })

  it('given localStorage.setItem throws, when toggleTheme is called, then still updates in-memory state', () => {
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('quota exceeded', 'QuotaExceededError')
    })

    useUiStore.getState().toggleTheme()

    expect(useUiStore.getState().theme).toBe('dark')
    vi.restoreAllMocks()
  })

  it('given sidebar closed, when toggleSidebar is called, then opens it', () => {
    useUiStore.getState().toggleSidebar()

    expect(useUiStore.getState().sidebarOpen).toBe(true)
  })

  it('given a message, when addToast is called, then appends a toast and returns its id', () => {
    const id = useUiStore.getState().addToast('Saved successfully', 'success')

    const toasts = useUiStore.getState().toasts
    expect(toasts).toHaveLength(1)
    expect(toasts[0]).toEqual({ id, message: 'Saved successfully', variant: 'success' })
  })

  it('given no variant, when addToast is called, then defaults to info', () => {
    useUiStore.getState().addToast('Just so you know')

    expect(useUiStore.getState().toasts[0].variant).toBe('info')
  })

  it('given an existing toast, when removeToast is called, then removes only that toast', () => {
    const keepId = useUiStore.getState().addToast('Keep me')
    const removeId = useUiStore.getState().addToast('Remove me')

    useUiStore.getState().removeToast(removeId)

    const toasts = useUiStore.getState().toasts
    expect(toasts).toHaveLength(1)
    expect(toasts[0].id).toBe(keepId)
  })
})
