import { useMemo } from 'react'
import { NavLink } from 'react-router-dom'
import { useInstanceStore } from '@/stores/instanceStore'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import { useUiStore } from '@/stores/uiStore'

interface NavItem {
  label: string
  path: string
}

export function Sidebar() {
  const sidebarOpen = useUiStore((state) => state.sidebarOpen)
  const toggleSidebar = useUiStore((state) => state.toggleSidebar)
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)
  const { data: systemConfig, isError: isConfigError } = useSystemConfig()
  const cliEnabled = !isConfigError && (systemConfig?.cliEnabled ?? true)

  const navItems = useMemo<NavItem[]>(() => {
    const keyBrowserPath = activeInstanceId
      ? `/instances/${encodeURIComponent(activeInstanceId)}/databases/${activeDatabase}/keys`
      : '/keys'
    const cliPath = activeInstanceId
      ? `/instances/${encodeURIComponent(activeInstanceId)}/databases/${activeDatabase}/cli`
      : '/cli'
    const dashboardPath = activeInstanceId
      ? `/instances/${encodeURIComponent(activeInstanceId)}/dashboard`
      : '/dashboard'

    const items: NavItem[] = [
      { label: 'Instances', path: '/instances' },
      { label: 'Key Browser', path: keyBrowserPath },
    ]
    if (cliEnabled) {
      items.push({ label: 'CLI Console', path: cliPath })
    }
    items.push(
      { label: 'Dashboard', path: dashboardPath },
      { label: 'Saved Views', path: '/views' },
    )
    return items
  }, [activeInstanceId, activeDatabase, cliEnabled])

  const closeSidebarIfOpen = () => {
    if (sidebarOpen) {
      toggleSidebar()
    }
  }

  return (
    <>
      {sidebarOpen && (
        <div className="fixed inset-0 z-40 bg-black/50 md:hidden" onClick={toggleSidebar} aria-hidden="true" />
      )}
      <nav
        id="main-sidebar"
        aria-label="Main navigation"
        className={`fixed inset-y-0 left-0 z-40 w-56 border-r bg-white px-2 py-4 transition-transform dark:border-neutral-700 dark:bg-neutral-900 md:static md:z-auto md:translate-x-0 ${
          sidebarOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <ul className="flex flex-col gap-1">
          {navItems.map((item) => (
            <li key={item.label}>
              <NavLink
                to={item.path}
                end
                onClick={closeSidebarIfOpen}
                className={({ isActive }) =>
                  `block rounded px-3 py-2 text-sm ${
                    isActive
                      ? 'bg-neutral-200 font-medium dark:bg-neutral-700'
                      : 'hover:bg-neutral-100 dark:hover:bg-neutral-800'
                  }`
                }
              >
                {item.label}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
    </>
  )
}
