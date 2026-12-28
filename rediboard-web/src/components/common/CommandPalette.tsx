import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Search } from 'lucide-react'
import { getStatusDotClass } from '@/lib/badgeStyles'
import { useUiStore } from '@/stores/uiStore'
import {
  type CommandGroup,
  type CommandPaletteItem,
  useCommandPaletteItems,
} from './useCommandPaletteItems'

const GROUP_ORDER: CommandGroup[] = ['Navigation', 'Instances', 'Databases', 'Preferences']

export function CommandPalette() {
  const open = useUiStore((state) => state.commandPaletteOpen)
  const setOpen = useUiStore((state) => state.setCommandPaletteOpen)
  const [query, setQuery] = useState('')
  const [selectedIndex, setSelectedIndex] = useState(0)
  const inputRef = useRef<HTMLInputElement>(null)
  const dialogRef = useRef<HTMLDivElement>(null)
  const previousActiveElement = useRef<HTMLElement | null>(null)
  const commands = useCommandPaletteItems()

  const closePalette = useCallback(() => {
    setQuery('')
    setSelectedIndex(0)
    setOpen(false)
  }, [setOpen])

  const filteredCommands = useMemo(() => {
    const normalized = query.trim().toLowerCase()
    if (!normalized) {
      return commands
    }
    return commands.filter(
      (command) =>
        command.label.toLowerCase().includes(normalized) ||
        command.subtitle?.toLowerCase().includes(normalized) ||
        command.group.toLowerCase().includes(normalized),
    )
  }, [commands, query])

  const groupedCommands = useMemo(
    () =>
      GROUP_ORDER.map((group) => ({
        group,
        items: filteredCommands
          .map((command, flatIndex) => ({ command, flatIndex }))
          .filter((entry) => entry.command.group === group),
      })).filter((section) => section.items.length > 0),
    [filteredCommands],
  )

  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent) {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        if (useUiStore.getState().commandPaletteOpen) {
          closePalette()
        } else {
          previousActiveElement.current = document.activeElement as HTMLElement
          setQuery('')
          setSelectedIndex(0)
          setOpen(true)
        }
      } else if (event.key === 'Escape' && useUiStore.getState().commandPaletteOpen) {
        closePalette()
      }
    }
    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [closePalette, setOpen])

  useEffect(() => {
    if (open) {
      inputRef.current?.focus()
    } else {
      previousActiveElement.current?.focus()
    }
  }, [open])

  function runCommand(command: CommandPaletteItem) {
    command.run()
    closePalette()
  }

  function handleDialogKeyDown(event: React.KeyboardEvent) {
    if (event.key === 'Tab') {
      const focusable = dialogRef.current?.querySelectorAll<HTMLElement>(
        'input, button:not([disabled])',
      )
      if (!focusable || focusable.length === 0) {
        return
      }
      const first = focusable[0]
      const last = focusable[focusable.length - 1]
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault()
        last.focus()
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault()
        first.focus()
      }
      return
    }
    if (filteredCommands.length === 0) {
      return
    }
    if (event.key === 'ArrowDown') {
      event.preventDefault()
      setSelectedIndex((prev) => (prev + 1) % filteredCommands.length)
    } else if (event.key === 'ArrowUp') {
      event.preventDefault()
      setSelectedIndex((prev) => (prev - 1 + filteredCommands.length) % filteredCommands.length)
    } else if (event.key === 'Enter') {
      event.preventDefault()
      runCommand(filteredCommands[selectedIndex])
    }
  }

  if (!open) {
    return null
  }

  return (
    <div
      className="fixed inset-0 z-[70] flex items-start justify-center bg-black/50 pt-20 backdrop-blur-[2px]"
      onClick={closePalette}
    >
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-label="Command palette"
        onKeyDown={handleDialogKeyDown}
        className="w-full max-w-lg overflow-hidden rounded-xl border border-neutral-200 bg-white shadow-2xl dark:border-neutral-700 dark:bg-neutral-900"
        onClick={(event) => event.stopPropagation()}
      >
        <div className="flex items-center gap-2 border-b border-neutral-200 px-3.5 py-2.5 dark:border-neutral-800">
          <Search aria-hidden="true" className="h-4 w-4 shrink-0 text-neutral-400" />
          <input
            ref={inputRef}
            value={query}
            onChange={(event) => {
              setQuery(event.target.value)
              setSelectedIndex(0)
            }}
            placeholder="Type a command, instance, or database…"
            aria-label="Command search"
            aria-activedescendant={filteredCommands[selectedIndex]?.id}
            className="w-full bg-transparent text-sm text-neutral-900 placeholder:text-neutral-400 focus:outline-none dark:text-neutral-100"
          />
          <kbd className="hidden rounded border border-neutral-300 bg-neutral-100 px-1.5 py-0.5 font-mono text-[10px] text-neutral-500 sm:inline dark:border-neutral-700 dark:bg-neutral-800 dark:text-neutral-400">
            ESC
          </kbd>
        </div>

        <ul className="max-h-80 overflow-y-auto p-2" role="listbox">
          {filteredCommands.length === 0 && (
            <li className="px-3 py-6 text-center text-sm text-neutral-500 dark:text-neutral-400">
              No matching commands
            </li>
          )}
          {groupedCommands.map((section) => (
            <li key={section.group} role="presentation" className="mb-1.5 last:mb-0">
              <p className="px-2.5 py-1 text-[10px] font-semibold uppercase tracking-wider text-neutral-400 dark:text-neutral-500">
                {section.group}
              </p>
              <ul>
                {section.items.map(({ command, flatIndex }) => (
                  <li key={command.id} id={command.id} role="option" aria-selected={flatIndex === selectedIndex}>
                    <button
                      type="button"
                      onClick={() => runCommand(command)}
                      className={`flex w-full items-center justify-between gap-2 rounded-md px-2.5 py-2 text-left text-sm transition-colors ${
                        flatIndex === selectedIndex
                          ? 'bg-red-50 text-red-900 dark:bg-red-950/40 dark:text-red-100'
                          : 'text-neutral-800 hover:bg-neutral-100 dark:text-neutral-200 dark:hover:bg-neutral-800'
                      }`}
                    >
                      <span className="flex min-w-0 items-center gap-2">
                        {command.status && (
                          <span aria-hidden="true" className={`h-2 w-2 shrink-0 rounded-full ${getStatusDotClass(command.status)}`} />
                        )}
                        <span className="truncate">{command.label}</span>
                      </span>
                      {command.subtitle && (
                        <span className="shrink-0 font-mono text-[11px] text-neutral-500 dark:text-neutral-400">
                          {command.subtitle}
                        </span>
                      )}
                    </button>
                  </li>
                ))}
              </ul>
            </li>
          ))}
        </ul>
      </div>
    </div>
  )
}
