import { create } from 'zustand'

export type Theme = 'light' | 'dark'

export interface Toast {
  id: string
  message: string
  variant: 'info' | 'success' | 'error'
}

export const THEME_STORAGE_KEY = 'rediboard-theme'
export const SIDEBAR_COLLAPSED_STORAGE_KEY = 'rediboard-sidebar-collapsed'

let fallbackToastSequence = 0

function generateToastId(): string {
  if (typeof globalThis.crypto?.randomUUID === 'function') {
    return globalThis.crypto.randomUUID()
  }
  fallbackToastSequence += 1
  return `toast-${Date.now()}-${fallbackToastSequence}`
}

function safeGetStorageItem(key: string): string | null {
  try {
    return localStorage.getItem(key)
  } catch {
    return null
  }
}

function safeSetStorageItem(key: string, value: string): void {
  try {
    localStorage.setItem(key, value)
  } catch {
    // Storage unavailable (e.g. sandboxed iframe, quota exceeded) — preference remains in memory.
  }
}

export function loadStoredTheme(): Theme {
  return safeGetStorageItem(THEME_STORAGE_KEY) === 'dark' ? 'dark' : 'light'
}

export function loadStoredSidebarCollapsed(): boolean {
  return safeGetStorageItem(SIDEBAR_COLLAPSED_STORAGE_KEY) === 'true'
}

interface UiState {
  theme: Theme
  toggleTheme: () => void
  sidebarOpen: boolean
  toggleSidebar: () => void
  sidebarCollapsed: boolean
  toggleSidebarCollapsed: () => void
  commandPaletteOpen: boolean
  setCommandPaletteOpen: (open: boolean) => void
  toggleCommandPalette: () => void
  toasts: Toast[]
  addToast: (message: string, variant?: Toast['variant']) => string
  removeToast: (id: string) => void
}

export const useUiStore = create<UiState>((set, get) => ({
  theme: loadStoredTheme(),
  toggleTheme: () => {
    const nextTheme: Theme = get().theme === 'light' ? 'dark' : 'light'
    safeSetStorageItem(THEME_STORAGE_KEY, nextTheme)
    set({ theme: nextTheme })
  },
  sidebarOpen: false,
  toggleSidebar: () => set((state) => ({ sidebarOpen: !state.sidebarOpen })),
  sidebarCollapsed: loadStoredSidebarCollapsed(),
  toggleSidebarCollapsed: () => {
    const nextCollapsed = !get().sidebarCollapsed
    safeSetStorageItem(SIDEBAR_COLLAPSED_STORAGE_KEY, String(nextCollapsed))
    set({ sidebarCollapsed: nextCollapsed })
  },
  commandPaletteOpen: false,
  setCommandPaletteOpen: (open) => set({ commandPaletteOpen: open }),
  toggleCommandPalette: () => set((state) => ({ commandPaletteOpen: !state.commandPaletteOpen })),
  toasts: [],
  addToast: (message, variant = 'info') => {
    const id = generateToastId()
    set((state) => ({ toasts: [...state.toasts, { id, message, variant }] }))
    return id
  },
  removeToast: (id) => set((state) => ({ toasts: state.toasts.filter((toast) => toast.id !== id) })),
}))
