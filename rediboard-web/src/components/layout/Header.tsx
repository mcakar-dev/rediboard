import { useEffect } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { useInstances } from '@/hooks/useInstances'
import {
  MAX_DATABASE_INDEX,
  MIN_DATABASE_INDEX,
  useInstanceStore,
} from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'

const DATABASE_OPTIONS = Array.from(
  { length: MAX_DATABASE_INDEX - MIN_DATABASE_INDEX + 1 },
  (_, index) => MIN_DATABASE_INDEX + index,
)

export function Header() {
  const navigate = useNavigate()
  const location = useLocation()
  const sidebarOpen = useUiStore((state) => state.sidebarOpen)
  const toggleSidebar = useUiStore((state) => state.toggleSidebar)
  const theme = useUiStore((state) => state.theme)
  const toggleTheme = useUiStore((state) => state.toggleTheme)

  const { data: instances } = useInstances()
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)
  const setActiveInstanceId = useInstanceStore((state) => state.setActiveInstanceId)
  const setActiveDatabase = useInstanceStore((state) => state.setActiveDatabase)
  const syncInstances = useInstanceStore((state) => state.syncInstances)

  useEffect(() => {
    if (instances && instances.length > 0) {
      syncInstances(instances)
    }
  }, [instances, syncInstances])

  const hasInstances = Boolean(instances && instances.length > 0)

  const isKeyBrowserView = (pathname: string): boolean =>
    pathname === '/keys' || /^\/instances\/[^/]+\/databases\/\d+\/keys(\/.*)?$/.test(pathname)

  const isCliView = (pathname: string): boolean =>
    pathname === '/cli' || /^\/instances\/[^/]+\/databases\/\d+\/cli(\/.*)?$/.test(pathname)

  const isDashboardView = (pathname: string): boolean =>
    pathname === '/dashboard' || /^\/instances\/[^/]+\/dashboard(\/.*)?$/.test(pathname)

  const handleInstanceChange = (newInstanceId: string) => {
    setActiveInstanceId(newInstanceId)
    if (!newInstanceId) {
      return
    }
    const encodedInstanceId = encodeURIComponent(newInstanceId)
    if (isKeyBrowserView(location.pathname)) {
      navigate(`/instances/${encodedInstanceId}/databases/${activeDatabase}/keys`)
    } else if (isCliView(location.pathname)) {
      navigate(`/instances/${encodedInstanceId}/databases/${activeDatabase}/cli`)
    } else if (isDashboardView(location.pathname)) {
      navigate(`/instances/${encodedInstanceId}/dashboard`)
    }
  }

  const handleDatabaseChange = (newDatabase: number) => {
    setActiveDatabase(newDatabase)
    if (!activeInstanceId) {
      return
    }
    const encodedInstanceId = encodeURIComponent(activeInstanceId)
    if (isKeyBrowserView(location.pathname)) {
      navigate(`/instances/${encodedInstanceId}/databases/${newDatabase}/keys`)
    } else if (isCliView(location.pathname)) {
      navigate(`/instances/${encodedInstanceId}/databases/${newDatabase}/cli`)
    }
  }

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
      <div className="flex items-center gap-3">
        <select
          aria-label="Active instance"
          value={activeInstanceId ?? ''}
          disabled={!hasInstances}
          onChange={(event) => handleInstanceChange(event.target.value)}
          className="rounded border border-neutral-300 bg-white px-2.5 py-1 text-xs font-medium text-neutral-800 disabled:cursor-not-allowed disabled:opacity-60 dark:border-neutral-700 dark:bg-neutral-800 dark:text-neutral-200"
        >
          {hasInstances ? (
            instances?.map((instance) => (
              <option key={instance.id} value={instance.id}>
                {instance.name}
              </option>
            ))
          ) : (
            <option value="">No instances</option>
          )}
        </select>
        <select
          aria-label="Active database"
          value={activeDatabase}
          disabled={!hasInstances}
          onChange={(event) => handleDatabaseChange(Number(event.target.value))}
          className="rounded border border-neutral-300 bg-white px-2.5 py-1 text-xs font-medium text-neutral-800 disabled:cursor-not-allowed disabled:opacity-60 dark:border-neutral-700 dark:bg-neutral-800 dark:text-neutral-200"
        >
          {DATABASE_OPTIONS.map((dbIndex) => (
            <option key={dbIndex} value={dbIndex}>
              {`DB ${dbIndex}`}
            </option>
          ))}
        </select>
        <button
          type="button"
          onClick={toggleTheme}
          aria-label="Toggle theme"
          className="rounded p-1.5 hover:bg-neutral-100 dark:hover:bg-neutral-800"
        >
          <span aria-hidden="true">{theme === 'dark' ? '☀️' : '🌙'}</span>
        </button>
      </div>
    </header>
  )
}
