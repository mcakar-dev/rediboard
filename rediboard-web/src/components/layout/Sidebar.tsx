import { useMemo } from 'react'
import { NavLink } from 'react-router-dom'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'

interface NavItem {
  label: string
  path?: string
}

export function Sidebar() {
  const sidebarOpen = useUiStore((state) => state.sidebarOpen)
  const toggleSidebar = useUiStore((state) => state.toggleSidebar)
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)

  const navItems = useMemo<NavItem[]>(() => {
    const keyBrowserPath = activeInstanceId
      ? `/instances/${encodeURIComponent(activeInstanceId)}/databases/${activeDatabase}/keys`
      : '/keys'
    const dashboardPath = activeInstanceId
      ? `/instances/${encodeURIComponent(activeInstanceId)}/dashboard`
      : '/dashboard'

    return [
      { label: 'Instances', path: '/instances' },
      { label: 'Key Browser', path: keyBrowserPath },
      { label: 'CLI Console' },
      { label: 'Dashboard', path: dashboardPath },
      { label: 'Saved Views', path: '/views' },
    ]
  }, [activeInstanceId, activeDatabase])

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
          {navItems.map((item) =>
            item.path ? (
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
            ) : (
              <li key={item.label}>
                <span
                  className="block cursor-not-allowed rounded px-3 py-2 text-sm text-neutral-400"
                  aria-disabled="true"
                >
                  {item.label}
                </span>
              </li>
            ),
          )}
        </ul>
      </nav>
    </>
  )
}
