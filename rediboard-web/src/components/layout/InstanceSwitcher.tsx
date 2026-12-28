import { useMemo, useState } from 'react'
import * as Popover from '@radix-ui/react-popover'
import { Check, ChevronDown, Lock, Search, Server } from 'lucide-react'
import { useLocation, useNavigate } from 'react-router-dom'
import type { InstanceSummary } from '@/api/types'
import { getStatusDotClass } from '@/lib/badgeStyles'
import { resolveInstanceSwitchPath } from '@/lib/instanceNavigation'
import { useInstanceStore } from '@/stores/instanceStore'
import { useUiStore } from '@/stores/uiStore'

export interface InstanceSwitcherProps {
  instances: InstanceSummary[]
}

export function InstanceSwitcher({ instances }: InstanceSwitcherProps) {
  const navigate = useNavigate()
  const location = useLocation()
  const [open, setOpen] = useState(false)
  const [search, setSearch] = useState('')

  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)
  const setActiveInstanceId = useInstanceStore((state) => state.setActiveInstanceId)
  const addToast = useUiStore((state) => state.addToast)

  const hasInstances = instances.length > 0
  const activeInstance = instances.find((item) => item.id === activeInstanceId)

  const filteredInstances = useMemo(() => {
    const query = search.trim().toLowerCase()
    if (!query) {
      return instances
    }
    return instances.filter(
      (item) =>
        item.name.toLowerCase().includes(query) ||
        item.host.toLowerCase().includes(query) ||
        item.id.toLowerCase().includes(query),
    )
  }, [instances, search])

  const handleOpenChange = (nextOpen: boolean) => {
    setOpen(nextOpen)
    if (!nextOpen) {
      setSearch('')
    }
  }

  const handleSelectInstance = (instance: InstanceSummary) => {
    setActiveInstanceId(instance.id)
    handleOpenChange(false)
    const targetPath = resolveInstanceSwitchPath(location.pathname, instance.id, activeDatabase)
    if (targetPath) {
      navigate(targetPath)
    } else {
      addToast(`Switched active instance to ${instance.name}`, 'info')
    }
  }

  return (
    <Popover.Root open={open} onOpenChange={handleOpenChange}>
      <Popover.Trigger asChild>
        <button
          type="button"
          aria-label="Active instance"
          disabled={!hasInstances}
          className="inline-flex h-8 min-w-0 max-w-[135px] items-center gap-1.5 rounded-md border border-neutral-300 bg-white px-2 text-xs font-medium text-neutral-800 shadow-2xs transition-colors hover:bg-neutral-50 disabled:cursor-not-allowed disabled:opacity-60 sm:max-w-[260px] sm:gap-2 sm:px-2.5 lg:max-w-[340px] dark:border-neutral-700 dark:bg-neutral-800 dark:text-neutral-100 dark:hover:bg-neutral-700/80"
        >
          {activeInstance ? (
            <span
              aria-hidden="true"
              className={`h-2 w-2 shrink-0 rounded-full ${getStatusDotClass(activeInstance.status)}`}
            />
          ) : (
            <Server aria-hidden="true" className="h-3.5 w-3.5 shrink-0 text-neutral-400" />
          )}
          <span className="min-w-0 truncate whitespace-nowrap lg:shrink-0">
            {activeInstance ? activeInstance.name : 'No instances'}
          </span>
          {activeInstance && (
            <span className="hidden truncate font-mono text-[10px] font-normal text-neutral-500 lg:inline dark:text-neutral-400">
              {`${activeInstance.host}:${activeInstance.port}`}
            </span>
          )}
          {activeInstance?.readOnly && (
            <span
              title="Read-Only instance"
              className="inline-flex shrink-0 items-center gap-0.5 rounded bg-amber-100 px-1 py-0.5 text-[9px] font-semibold uppercase text-amber-800 lg:hidden dark:bg-amber-900/50 dark:text-amber-300"
            >
              <Lock aria-hidden="true" className="h-2.5 w-2.5" />
              RO
            </span>
          )}
          <ChevronDown aria-hidden="true" className="h-3.5 w-3.5 shrink-0 text-neutral-400" />
        </button>
      </Popover.Trigger>

      <Popover.Portal>
        <Popover.Content
          align="start"
          sideOffset={6}
          className="z-[60] w-80 overflow-hidden rounded-lg border border-neutral-200 bg-white shadow-xl dark:border-neutral-700 dark:bg-neutral-900"
        >
          <div className="flex items-center gap-2 border-b border-neutral-200 px-3 py-2 dark:border-neutral-800">
            <Search aria-hidden="true" className="h-3.5 w-3.5 shrink-0 text-neutral-400" />
            <input
              type="search"
              aria-label="Search instances"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Search instances…"
              className="w-full bg-transparent text-xs text-neutral-900 placeholder:text-neutral-400 focus:outline-none dark:text-neutral-100"
            />
          </div>

          <ul role="listbox" aria-label="Configured instances" className="max-h-72 overflow-y-auto p-1.5">
            {filteredInstances.length === 0 ? (
              <li className="px-3 py-4 text-center text-xs text-neutral-500 dark:text-neutral-400">
                No matching instances
              </li>
            ) : (
              filteredInstances.map((instance) => {
                const isSelected = instance.id === activeInstanceId
                return (
                  <li key={instance.id} role="option" aria-selected={isSelected}>
                    <button
                      type="button"
                      onClick={() => handleSelectInstance(instance)}
                      className={`flex w-full items-center gap-2.5 rounded-md px-2.5 py-2 text-left transition-colors ${
                        isSelected
                          ? 'bg-red-50 text-red-900 dark:bg-red-950/40 dark:text-red-100'
                          : 'text-neutral-800 hover:bg-neutral-100 dark:text-neutral-200 dark:hover:bg-neutral-800'
                      }`}
                    >
                      <span
                        aria-hidden="true"
                        className={`h-2 w-2 shrink-0 rounded-full ${getStatusDotClass(instance.status)}`}
                      />
                      <div className="min-w-0 flex-1">
                        <div className="flex items-center gap-1.5">
                          <span className="truncate text-xs font-semibold">{instance.name}</span>
                          <span className="shrink-0 rounded bg-neutral-100 px-1 py-0.5 text-[9px] font-medium uppercase text-neutral-600 dark:bg-neutral-800 dark:text-neutral-400">
                            {instance.mode}
                          </span>
                          {instance.readOnly && (
                            <span className="inline-flex shrink-0 items-center gap-0.5 rounded bg-amber-100 px-1 py-0.5 text-[9px] font-semibold uppercase text-amber-800 dark:bg-amber-900/50 dark:text-amber-300">
                              <Lock aria-hidden="true" className="h-2.5 w-2.5" />
                              RO
                            </span>
                          )}
                        </div>
                        <p className="truncate font-mono text-[10px] text-neutral-500 dark:text-neutral-400">
                          {`${instance.host}:${instance.port}`}
                        </p>
                      </div>
                      {isSelected && (
                        <Check
                          aria-hidden="true"
                          className="h-3.5 w-3.5 shrink-0 text-red-600 dark:text-red-400"
                        />
                      )}
                    </button>
                  </li>
                )
              })
            )}
          </ul>
        </Popover.Content>
      </Popover.Portal>
    </Popover.Root>
  )
}
