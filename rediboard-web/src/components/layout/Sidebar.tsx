import { type ComponentType, useMemo } from 'react'
import {
  Bookmark,
  KeyRound,
  LayoutDashboard,
  PanelLeftClose,
  PanelLeftOpen,
  Server,
  Terminal,
} from 'lucide-react'
import { NavLink } from 'react-router-dom'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import {
  buildCliPath,
  buildDashboardPath,
  buildKeyBrowserPath,
} from '@/lib/instanceNavigation'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'

interface NavItem {
  label: string
  path: string
  icon: ComponentType<{ className?: string; 'aria-hidden'?: boolean | 'true' | 'false' }>
}

interface NavSection {
  title: string
  items: NavItem[]
}

export function Sidebar() {
  const sidebarOpen = useUiStore((state) => state.sidebarOpen)
  const toggleSidebar = useUiStore((state) => state.toggleSidebar)
  const sidebarCollapsed = useUiStore((state) => state.sidebarCollapsed)
  const toggleSidebarCollapsed = useUiStore((state) => state.toggleSidebarCollapsed)
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)
  const { data: systemConfig, isError: isConfigError } = useSystemConfig()
  const cliEnabled = !isConfigError && (systemConfig?.cliEnabled ?? true)

  const sections = useMemo<NavSection[]>(() => {
    const workspaceItems: NavItem[] = [
      {
        label: 'Dashboard',
        path: activeInstanceId ? buildDashboardPath(activeInstanceId) : '/dashboard',
        icon: LayoutDashboard,
      },
      {
        label: 'Key Browser',
        path: activeInstanceId ? buildKeyBrowserPath(activeInstanceId, activeDatabase) : '/keys',
        icon: KeyRound,
      },
    ]
    if (cliEnabled) {
      workspaceItems.push({
        label: 'CLI Console',
        path: activeInstanceId ? buildCliPath(activeInstanceId, activeDatabase) : '/cli',
        icon: Terminal,
      })
    }

    return [
      { title: 'Workspace', items: workspaceItems },
      {
        title: 'Manage',
        items: [
          { label: 'Instances', path: '/instances', icon: Server },
          { label: 'Saved Views', path: '/views', icon: Bookmark },
        ],
      },
    ]
  }, [activeInstanceId, activeDatabase, cliEnabled])

  const closeSidebarIfOpen = () => {
    if (sidebarOpen) {
      toggleSidebar()
    }
  }

  return (
    <>
      {sidebarOpen && (
        <div
          className="fixed inset-0 z-40 bg-black/50 md:hidden"
          onClick={toggleSidebar}
          aria-hidden="true"
        />
      )}
      <nav
        id="main-sidebar"
        aria-label="Main navigation"
        className={`fixed top-13 bottom-0 left-0 z-40 flex w-56 flex-col justify-between border-r border-neutral-200 bg-white px-2.5 py-3 transition-[transform,width] duration-150 dark:border-neutral-800 dark:bg-neutral-900 md:static md:top-auto md:bottom-auto md:z-auto md:translate-x-0 ${
          sidebarCollapsed ? 'md:w-14 md:px-2' : 'md:w-56'
        } ${sidebarOpen ? 'translate-x-0' : '-translate-x-full'}`}
      >
        <div className="space-y-5">
          {sections.map((section) => (
            <div key={section.title} className="space-y-1">
              {!sidebarCollapsed && (
                <p className="px-2.5 pb-1 text-[10px] font-semibold uppercase tracking-wider text-neutral-400 dark:text-neutral-500">
                  {section.title}
                </p>
              )}
              <ul className="flex flex-col gap-0.5">
                {section.items.map((item) => {
                  const Icon = item.icon
                  return (
                    <li key={item.label}>
                      <NavLink
                        to={item.path}
                        end
                        title={sidebarCollapsed ? item.label : undefined}
                        onClick={closeSidebarIfOpen}
                        className={({ isActive }) =>
                          `flex items-center gap-2.5 rounded-md px-2.5 py-2 text-sm transition-colors ${
                            sidebarCollapsed ? 'md:justify-center md:px-0' : ''
                          } ${
                            isActive
                              ? 'bg-red-50 font-medium text-red-700 dark:bg-red-950/40 dark:text-red-300'
                              : 'text-neutral-700 hover:bg-neutral-100 hover:text-neutral-900 dark:text-neutral-300 dark:hover:bg-neutral-800 dark:hover:text-neutral-100'
                          }`
                        }
                      >
                        <Icon aria-hidden="true" className="h-4 w-4 shrink-0" />
                        <span className={sidebarCollapsed ? 'md:sr-only' : 'truncate'}>
                          {item.label}
                        </span>
                      </NavLink>
                    </li>
                  )
                })}
              </ul>
            </div>
          ))}
        </div>

        <div className="hidden border-t border-neutral-200 pt-2 md:block dark:border-neutral-800">
          <button
            type="button"
            onClick={toggleSidebarCollapsed}
            aria-label={sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            aria-expanded={!sidebarCollapsed}
            className={`flex w-full items-center gap-2 rounded-md px-2.5 py-1.5 text-xs font-medium text-neutral-500 transition-colors hover:bg-neutral-100 hover:text-neutral-800 dark:text-neutral-400 dark:hover:bg-neutral-800 dark:hover:text-neutral-200 ${
              sidebarCollapsed ? 'justify-center px-0' : ''
            }`}
          >
            {sidebarCollapsed ? (
              <PanelLeftOpen aria-hidden="true" className="h-4 w-4" />
            ) : (
              <>
                <PanelLeftClose aria-hidden="true" className="h-4 w-4" />
                <span>Collapse</span>
              </>
            )}
          </button>
        </div>
      </nav>
    </>
  )
}
