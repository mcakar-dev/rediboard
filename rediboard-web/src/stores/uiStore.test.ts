import { beforeEach, describe, expect, it, vi } from 'vitest'
import { THEME_STORAGE_KEY, loadStoredTheme, useUiStore } from './uiStore'

describe('loadStoredTheme', () => {
  beforeEach(() => {
    localStorage.clear()
  })

  it('givenNoStoredTheme_whenLoaded_thenDefaultsToLight', () => {
    expect(loadStoredTheme()).toBe('light')
  })

  it('givenUnrecognizedStoredValue_whenLoaded_thenDefaultsToLight', () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'sepia')

    expect(loadStoredTheme()).toBe('light')
  })

  it('givenStoredDarkTheme_whenLoaded_thenReturnsDark', () => {
    localStorage.setItem(THEME_STORAGE_KEY, 'dark')

    expect(loadStoredTheme()).toBe('dark')
  })

  it('givenLocalStorageAccessThrows_whenLoaded_thenDefaultsToLightInsteadOfCrashing', () => {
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

  it('givenLightTheme_whenToggleThemeCalled_thenSwitchesToDarkAndPersistsIt', () => {
    useUiStore.getState().toggleTheme()

    expect(useUiStore.getState().theme).toBe('dark')
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark')
  })

  it('givenDarkTheme_whenToggleThemeCalled_thenSwitchesBackToLightAndPersistsIt', () => {
    useUiStore.setState({ theme: 'dark' })

    useUiStore.getState().toggleTheme()

    expect(useUiStore.getState().theme).toBe('light')
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('light')
  })

  it('givenLocalStorageSetItemThrows_whenToggleThemeCalled_thenStillUpdatesInMemoryState', () => {
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('quota exceeded', 'QuotaExceededError')
    })

    useUiStore.getState().toggleTheme()

    expect(useUiStore.getState().theme).toBe('dark')
    vi.restoreAllMocks()
  })

  it('givenSidebarClosed_whenToggleSidebarCalled_thenOpensIt', () => {
    useUiStore.getState().toggleSidebar()

    expect(useUiStore.getState().sidebarOpen).toBe(true)
  })

  it('givenMessage_whenAddToastCalled_thenAppendsToastAndReturnsItsId', () => {
    const id = useUiStore.getState().addToast('Saved successfully', 'success')

    const toasts = useUiStore.getState().toasts
    expect(toasts).toHaveLength(1)
    expect(toasts[0]).toEqual({ id, message: 'Saved successfully', variant: 'success' })
  })

  it('givenNoVariant_whenAddToastCalled_thenDefaultsToInfo', () => {
    useUiStore.getState().addToast('Just so you know')

    expect(useUiStore.getState().toasts[0].variant).toBe('info')
  })

  it('givenExistingToast_whenRemoveToastCalled_thenRemovesOnlyThatToast', () => {
    const keepId = useUiStore.getState().addToast('Keep me')
    const removeId = useUiStore.getState().addToast('Remove me')

    useUiStore.getState().removeToast(removeId)

    const toasts = useUiStore.getState().toasts
    expect(toasts).toHaveLength(1)
    expect(toasts[0].id).toBe(keepId)
  })

  it('givenNonSecureContextWithoutRandomUuid_whenAddToastCalled_thenUsesMonotonicFallbackId', () => {
    vi.stubGlobal('crypto', { ...globalThis.crypto, randomUUID: undefined })
    try {
      const id1 = useUiStore.getState().addToast('Fallback toast 1')
      const id2 = useUiStore.getState().addToast('Fallback toast 2')

      expect(id1).toMatch(/^toast-\d+-\d+$/)
      expect(id2).toMatch(/^toast-\d+-\d+$/)
      expect(id1).not.toBe(id2)
    } finally {
      vi.unstubAllGlobals()
    }
  })
})
