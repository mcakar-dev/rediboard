import { useEffect } from 'react'
import { Lock, Menu, Moon, Search, Sun } from 'lucide-react'
import { BrandLogo } from '@/components/common/BrandLogo'
import { useInstances } from '@/hooks/useInstances'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'
import { DatabaseSwitcher } from './DatabaseSwitcher'
import { InstanceSwitcher } from './InstanceSwitcher'

export function Header() {
  const sidebarOpen = useUiStore((state) => state.sidebarOpen)
  const toggleSidebar = useUiStore((state) => state.toggleSidebar)
  const theme = useUiStore((state) => state.theme)
  const toggleTheme = useUiStore((state) => state.toggleTheme)
  const setCommandPaletteOpen = useUiStore((state) => state.setCommandPaletteOpen)

  const { data: instances } = useInstances()
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const syncInstances = useInstanceStore((state) => state.syncInstances)

  useEffect(() => {
    if (instances && instances.length > 0) {
      syncInstances(instances)
    }
  }, [instances, syncInstances])

  const instanceList = instances ?? []
  const hasInstances = instanceList.length > 0
  const activeInstance = instanceList.find((instance) => instance.id === activeInstanceId)

  return (
    <header className="relative z-50 flex h-13 shrink-0 items-center justify-between gap-2 border-b border-neutral-200 bg-white px-2.5 sm:gap-3 sm:px-3.5 dark:border-neutral-800 dark:bg-neutral-900">
      <div className="flex min-w-0 flex-1 items-center gap-1.5 sm:gap-2.5">
        <button
          type="button"
          onClick={toggleSidebar}
          aria-label="Toggle sidebar"
          aria-expanded={sidebarOpen}
          aria-controls="main-sidebar"
          className="shrink-0 rounded-md p-1.5 text-neutral-600 hover:bg-neutral-100 hover:text-neutral-900 md:hidden dark:text-neutral-400 dark:hover:bg-neutral-800 dark:hover:text-neutral-100"
        >
          <Menu aria-hidden="true" className="h-4 w-4" />
        </button>

        <div className="flex shrink-0 items-center gap-2">
          <BrandLogo className="h-6 w-6" />
          <h1 className="sr-only text-base font-bold tracking-tight text-neutral-900 sm:not-sr-only dark:text-neutral-100">
            RediBoard
          </h1>
        </div>

        <span
          aria-hidden="true"
          className="hidden h-5 w-px shrink-0 bg-neutral-200 sm:block dark:bg-neutral-800"
        />

        <div className="flex min-w-0 flex-1 items-center gap-1.5 sm:gap-2">
          <InstanceSwitcher instances={instanceList} />
          <DatabaseSwitcher disabled={!hasInstances} />
          {activeInstance?.readOnly && (
            <span
              data-testid="header-readonly-badge"
              className="hidden items-center gap-1 rounded-full bg-amber-100 px-2.5 py-0.5 text-[11px] font-semibold text-amber-800 lg:inline-flex dark:bg-amber-900/50 dark:text-amber-300"
            >
              <Lock aria-hidden="true" className="h-3 w-3" />
              Read-Only
            </span>
          )}
        </div>
      </div>

      <div className="flex shrink-0 items-center gap-2">
        <button
          type="button"
          onClick={() => setCommandPaletteOpen(true)}
          aria-label="Open command palette"
          className="inline-flex h-8 items-center gap-2 rounded-md border border-neutral-200 bg-neutral-50 px-2.5 text-xs text-neutral-500 transition-colors hover:border-neutral-300 hover:text-neutral-800 dark:border-neutral-700 dark:bg-neutral-800/70 dark:text-neutral-400 dark:hover:border-neutral-600 dark:hover:text-neutral-200"
        >
          <Search aria-hidden="true" className="h-3.5 w-3.5" />
          <span className="hidden sm:inline">Search…</span>
          <kbd className="hidden rounded border border-neutral-300 bg-white px-1 py-0.5 font-mono text-[10px] text-neutral-500 md:inline dark:border-neutral-600 dark:bg-neutral-900 dark:text-neutral-400">
            ⌘K
          </kbd>
        </button>

        <button
          type="button"
          onClick={toggleTheme}
          aria-label="Toggle theme"
          className="inline-flex h-8 w-8 items-center justify-center rounded-md text-neutral-600 transition-colors hover:bg-neutral-100 hover:text-neutral-900 dark:text-neutral-400 dark:hover:bg-neutral-800 dark:hover:text-neutral-100"
        >
          {theme === 'dark' ? (
            <Sun aria-hidden="true" className="h-4 w-4" />
          ) : (
            <Moon aria-hidden="true" className="h-4 w-4" />
          )}
        </button>
      </div>
    </header>
  )
}
