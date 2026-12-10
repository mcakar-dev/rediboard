import { create } from 'zustand'

export type Theme = 'light' | 'dark'

export interface Toast {
  id: string
  message: string
  variant: 'info' | 'success' | 'error'
}

export const THEME_STORAGE_KEY = 'rediboard-theme'

let fallbackToastSequence = 0

function generateToastId(): string {
  if (typeof globalThis.crypto?.randomUUID === 'function') {
    return globalThis.crypto.randomUUID()
  }
  fallbackToastSequence += 1
  return `toast-${Date.now()}-${fallbackToastSequence}`
}

function safeGetStoredTheme(): string | null {
  try {
    return localStorage.getItem(THEME_STORAGE_KEY)
  } catch {
    return null
  }
}

function safeSetStoredTheme(theme: Theme): void {
  try {
    localStorage.setItem(THEME_STORAGE_KEY, theme)
  } catch {
    // Storage unavailable (e.g. sandboxed iframe, quota exceeded) — theme just won't persist.
  }
}

export function loadStoredTheme(): Theme {
  return safeGetStoredTheme() === 'dark' ? 'dark' : 'light'
}

interface UiState {
  theme: Theme
  toggleTheme: () => void
  sidebarOpen: boolean
  toggleSidebar: () => void
  toasts: Toast[]
  addToast: (message: string, variant?: Toast['variant']) => string
  removeToast: (id: string) => void
}

export const useUiStore = create<UiState>((set, get) => ({
  theme: loadStoredTheme(),
  toggleTheme: () => {
    const nextTheme: Theme = get().theme === 'light' ? 'dark' : 'light'
    safeSetStoredTheme(nextTheme)
    set({ theme: nextTheme })
  },
  sidebarOpen: false,
  toggleSidebar: () => set((state) => ({ sidebarOpen: !state.sidebarOpen })),
  toasts: [],
  addToast: (message, variant = 'info') => {
    const id = generateToastId()
    set((state) => ({ toasts: [...state.toasts, { id, message, variant }] }))
    return id
  },
  removeToast: (id) => set((state) => ({ toasts: state.toasts.filter((toast) => toast.id !== id) })),
}))
