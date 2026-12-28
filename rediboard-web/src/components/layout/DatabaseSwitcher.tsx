import { useState } from 'react'
import * as Popover from '@radix-ui/react-popover'
import { ChevronDown, Database } from 'lucide-react'
import { useLocation, useNavigate } from 'react-router-dom'
import { DEFAULT_INFO_SECTION, useInstanceInfo } from '@/hooks/useMonitoring'
import { resolveDatabaseSwitchPath } from '@/lib/instanceNavigation'
import {
  MAX_DATABASE_INDEX,
  MIN_DATABASE_INDEX,
  useInstanceStore,
} from '@/stores/instanceStore'

export const DATABASE_INFO_STALE_TIME_MS = 15_000

const DATABASE_OPTIONS = Array.from(
  { length: MAX_DATABASE_INDEX - MIN_DATABASE_INDEX + 1 },
  (_, index) => MIN_DATABASE_INDEX + index,
)

export interface DatabaseSwitcherProps {
  disabled: boolean
}

export function DatabaseSwitcher({ disabled }: DatabaseSwitcherProps) {
  const navigate = useNavigate()
  const location = useLocation()
  const [open, setOpen] = useState(false)

  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)
  const setActiveDatabase = useInstanceStore((state) => state.setActiveDatabase)

  const { data: instanceInfo, isFetching } = useInstanceInfo(
    open ? activeInstanceId : null,
    DEFAULT_INFO_SECTION,
    DATABASE_INFO_STALE_TIME_MS,
  )

  const handleSelectDatabase = (dbIndex: number) => {
    setActiveDatabase(dbIndex)
    setOpen(false)
    if (!activeInstanceId) {
      return
    }
    const targetPath = resolveDatabaseSwitchPath(location.pathname, activeInstanceId, dbIndex)
    if (targetPath) {
      navigate(targetPath)
    }
  }

  return (
    <Popover.Root open={open} onOpenChange={setOpen}>
      <Popover.Trigger asChild>
        <button
          type="button"
          aria-label="Active database"
          disabled={disabled}
          className="inline-flex h-8 shrink-0 items-center gap-1 whitespace-nowrap rounded-md border border-neutral-300 bg-white px-2 font-mono text-xs font-medium text-neutral-800 shadow-2xs transition-colors hover:bg-neutral-50 disabled:cursor-not-allowed disabled:opacity-60 sm:gap-1.5 sm:px-2.5 dark:border-neutral-700 dark:bg-neutral-800 dark:text-neutral-100 dark:hover:bg-neutral-700/80"
        >
          <Database aria-hidden="true" className="hidden h-3.5 w-3.5 shrink-0 text-neutral-400 sm:block" />
          <span>{`DB ${activeDatabase}`}</span>
          <ChevronDown aria-hidden="true" className="h-3.5 w-3.5 shrink-0 text-neutral-400" />
        </button>
      </Popover.Trigger>

      <Popover.Portal>
        <Popover.Content
          align="start"
          sideOffset={6}
          className="z-[60] w-64 rounded-lg border border-neutral-200 bg-white p-2.5 shadow-xl dark:border-neutral-700 dark:bg-neutral-900"
        >
          <div className="mb-2 flex items-center justify-between px-1">
            <p className="text-[11px] font-semibold uppercase tracking-wider text-neutral-500 dark:text-neutral-400">
              Select Database
            </p>
            {isFetching && !instanceInfo && (
              <span className="text-[10px] text-neutral-400 dark:text-neutral-500">Loading…</span>
            )}
          </div>
          <div className="grid grid-cols-4 gap-1.5" role="group" aria-label="Logical databases">
            {DATABASE_OPTIONS.map((dbIndex) => {
              const isSelected = dbIndex === activeDatabase
              const keyCount = instanceInfo?.keyspace?.[`db${dbIndex}`]?.keys
              const hasKeys = typeof keyCount === 'number' && keyCount > 0
              return (
                <button
                  key={dbIndex}
                  type="button"
                  aria-label={
                    hasKeys ? `DB ${dbIndex} (${keyCount.toLocaleString()} keys)` : `DB ${dbIndex}`
                  }
                  aria-pressed={isSelected}
                  onClick={() => handleSelectDatabase(dbIndex)}
                  className={`flex flex-col items-center justify-center rounded-md border px-1 py-1.5 font-mono text-xs transition-colors ${
                    isSelected
                      ? 'border-red-500 bg-red-50 font-semibold text-red-700 dark:border-red-500/80 dark:bg-red-950/50 dark:text-red-300'
                      : hasKeys
                        ? 'border-emerald-200 bg-emerald-50/50 text-neutral-800 hover:bg-emerald-50 dark:border-emerald-800/60 dark:bg-emerald-950/30 dark:text-neutral-200 dark:hover:bg-emerald-950/60'
                        : 'border-neutral-200 bg-white text-neutral-700 hover:bg-neutral-100 dark:border-neutral-800 dark:bg-neutral-900 dark:text-neutral-300 dark:hover:bg-neutral-800'
                  }`}
                >
                  <span>{`DB ${dbIndex}`}</span>
                  {hasKeys && (
                    <span className="text-[9px] font-normal text-emerald-700 dark:text-emerald-400">
                      {keyCount.toLocaleString()}
                    </span>
                  )}
                </button>
              )
            })}
          </div>
        </Popover.Content>
      </Popover.Portal>
    </Popover.Root>
  )
}
