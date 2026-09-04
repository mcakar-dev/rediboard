import { useUiStore } from '@/stores/uiStore'

export function Header() {
  const sidebarOpen = useUiStore((state) => state.sidebarOpen)
  const toggleSidebar = useUiStore((state) => state.toggleSidebar)
  const theme = useUiStore((state) => state.theme)
  const toggleTheme = useUiStore((state) => state.toggleTheme)

  return (
    <header className="relative z-50 flex items-center justify-between border-b bg-white px-4 py-3 dark:border-neutral-700 dark:bg-neutral-900">
      <div className="flex items-center gap-2">
        <button
          type="button"
          onClick={toggleSidebar}
          aria-label="Toggle sidebar"
          aria-expanded={sidebarOpen}
          aria-controls="main-sidebar"
          className="rounded p-1.5 hover:bg-neutral-100 md:hidden dark:hover:bg-neutral-800"
        >
          <span aria-hidden="true">☰</span>
        </button>
        <h1 className="text-lg font-semibold">RediBoard</h1>
      </div>
      <button
        type="button"
        onClick={toggleTheme}
        aria-label="Toggle theme"
        className="rounded p-1.5 hover:bg-neutral-100 dark:hover:bg-neutral-800"
      >
        <span aria-hidden="true">{theme === 'dark' ? '☀️' : '🌙'}</span>
      </button>
    </header>
  )
}
