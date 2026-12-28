import { useMemo } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import type { ConnectionStatus } from '@/api/types'
import { useInstances } from '@/hooks/useInstances'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import {
  buildCliPath,
  buildDashboardPath,
  buildKeyBrowserPath,
  resolveDatabaseSwitchPath,
  resolveInstanceSwitchPath,
} from '@/lib/instanceNavigation'
import {
  MAX_DATABASE_INDEX,
  MIN_DATABASE_INDEX,
  useInstanceStore,
} from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'

export type CommandGroup = 'Navigation' | 'Instances' | 'Databases' | 'Preferences'

export interface CommandPaletteItem {
  id: string
  group: CommandGroup
  label: string
  subtitle?: string
  status?: ConnectionStatus
  run: () => void
}

const DATABASE_INDICES = Array.from(
  { length: MAX_DATABASE_INDEX - MIN_DATABASE_INDEX + 1 },
  (_, index) => MIN_DATABASE_INDEX + index,
)

export function useCommandPaletteItems(): CommandPaletteItem[] {
  const navigate = useNavigate()
  const location = useLocation()
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)
  const setActiveInstanceId = useInstanceStore((state) => state.setActiveInstanceId)
  const setActiveDatabase = useInstanceStore((state) => state.setActiveDatabase)
  const toggleTheme = useUiStore((state) => state.toggleTheme)
  const addToast = useUiStore((state) => state.addToast)
  const { data: systemConfig, isError: isConfigError } = useSystemConfig()
  const { data: instances } = useInstances()
  const cliEnabled = !isConfigError && (systemConfig?.cliEnabled ?? true)

  return useMemo<CommandPaletteItem[]>(() => {
    const items: CommandPaletteItem[] = [
      {
        id: 'go-instances',
        group: 'Navigation',
        label: 'Go to Instances',
        run: () => navigate('/instances'),
      },
      {
        id: 'go-keys',
        group: 'Navigation',
        label: 'Go to Key Browser',
        run: () =>
          navigate(
            activeInstanceId ? buildKeyBrowserPath(activeInstanceId, activeDatabase) : '/keys',
          ),
      },
      ...(cliEnabled
        ? [
            {
              id: 'go-cli',
              group: 'Navigation' as const,
              label: 'Go to CLI Console',
              run: () =>
                navigate(
                  activeInstanceId ? buildCliPath(activeInstanceId, activeDatabase) : '/cli',
                ),
            },
          ]
        : []),
      {
        id: 'go-dashboard',
        group: 'Navigation',
        label: 'Go to Dashboard',
        run: () =>
          navigate(activeInstanceId ? buildDashboardPath(activeInstanceId) : '/dashboard'),
      },
      {
        id: 'go-views',
        group: 'Navigation',
        label: 'Go to Saved Views',
        run: () => navigate('/views'),
      },
    ]

    if (instances && instances.length > 0) {
      for (const instance of instances) {
        items.push({
          id: `switch-instance-${instance.id}`,
          group: 'Instances',
          label: `Switch to ${instance.name}`,
          subtitle: `${instance.host}:${instance.port}`,
          status: instance.status,
          run: () => {
            setActiveInstanceId(instance.id)
            const targetPath = resolveInstanceSwitchPath(
              location.pathname,
              instance.id,
              activeDatabase,
            )
            if (targetPath) {
              navigate(targetPath)
            } else {
              addToast(`Switched active instance to ${instance.name}`, 'info')
            }
          },
        })
      }

      for (const dbIndex of DATABASE_INDICES) {
        items.push({
          id: `switch-db-${dbIndex}`,
          group: 'Databases',
          label: `Switch to DB ${dbIndex}`,
          run: () => {
            setActiveDatabase(dbIndex)
            if (!activeInstanceId) {
              return
            }
            const targetPath = resolveDatabaseSwitchPath(
              location.pathname,
              activeInstanceId,
              dbIndex,
            )
            if (targetPath) {
              navigate(targetPath)
            }
          },
        })
      }
    }

    items.push({
      id: 'toggle-theme',
      group: 'Preferences',
      label: 'Toggle dark/light theme',
      run: () => toggleTheme(),
    })

    return items
  }, [
    navigate,
    location.pathname,
    activeInstanceId,
    activeDatabase,
    setActiveInstanceId,
    setActiveDatabase,
    cliEnabled,
    toggleTheme,
    addToast,
    instances,
  ])
}
