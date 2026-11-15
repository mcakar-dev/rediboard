import { useEffect, useMemo, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useInstanceStore } from '@/stores/instanceStore'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import { useUiStore } from '@/stores/uiStore'

interface Command {
  id: string
  label: string
  run: () => void
}

export function CommandPalette() {
  const [open, setOpen] = useState(false)
  const [query, setQuery] = useState('')
  const [selectedIndex, setSelectedIndex] = useState(0)
  const navigate = useNavigate()
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)
  const toggleTheme = useUiStore((state) => state.toggleTheme)
  const { data: systemConfig, isError: isConfigError } = useSystemConfig()
  const cliEnabled = !isConfigError && (systemConfig?.cliEnabled ?? true)
  const inputRef = useRef<HTMLInputElement>(null)
  const dialogRef = useRef<HTMLDivElement>(null)
  const previousActiveElement = useRef<HTMLElement | null>(null)

  const commands = useMemo<Command[]>(
    () => [
      { id: 'go-instances', label: 'Go to Instances', run: () => navigate('/instances') },
      {
        id: 'go-keys',
        label: 'Go to Key Browser',
        run: () => {
          if (activeInstanceId) {
            navigate(
              `/instances/${encodeURIComponent(activeInstanceId)}/databases/${activeDatabase}/keys`,
            )
          } else {
            navigate('/keys')
          }
        },
      },
      ...(cliEnabled
        ? [
            {
              id: 'go-cli',
              label: 'Go to CLI Console',
              run: () => {
                if (activeInstanceId) {
                  navigate(
                    `/instances/${encodeURIComponent(activeInstanceId)}/databases/${activeDatabase}/cli`,
                  )
                } else {
                  navigate('/cli')
                }
              },
            },
          ]
        : []),
      {
        id: 'go-dashboard',
        label: 'Go to Dashboard',
        run: () => {
          if (activeInstanceId) {
            navigate(`/instances/${encodeURIComponent(activeInstanceId)}/dashboard`)
          } else {
            navigate('/dashboard')
          }
        },
      },
      { id: 'go-views', label: 'Go to Saved Views', run: () => navigate('/views') },
      { id: 'toggle-theme', label: 'Toggle dark/light theme', run: () => toggleTheme() },
    ],
    [navigate, activeInstanceId, activeDatabase, cliEnabled, toggleTheme],
  )

  const filteredCommands = useMemo(
    () => commands.filter((command) => command.label.toLowerCase().includes(query.toLowerCase())),
    [commands, query],
  )

  useEffect(() => {
    function handleKeyDown(event: KeyboardEvent) {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        setOpen((previous) => {
          const next = !previous
          if (next) {
            previousActiveElement.current = document.activeElement as HTMLElement
          }
          return next
        })
        setQuery('')
        setSelectedIndex(0)
      } else if (event.key === 'Escape') {
        setOpen((previous) => (previous ? false : previous))
      }
    }
    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [])

  useEffect(() => {
    if (open) {
      inputRef.current?.focus()
    } else {
      previousActiveElement.current?.focus()
    }
  }, [open])

  function runCommand(command: Command) {
    command.run()
    setOpen(false)
  }

  function handleDialogKeyDown(event: React.KeyboardEvent) {
    if (event.key === 'Tab') {
      const focusable = dialogRef.current?.querySelectorAll<HTMLElement>('input, button:not([disabled])')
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
      setSelectedIndex((previous) => (previous + 1) % filteredCommands.length)
    } else if (event.key === 'ArrowUp') {
      event.preventDefault()
      setSelectedIndex((previous) => (previous - 1 + filteredCommands.length) % filteredCommands.length)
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
      className="fixed inset-0 z-50 flex items-start justify-center bg-black/50 pt-24"
      onClick={() => setOpen(false)}
    >
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-label="Command palette"
        onKeyDown={handleDialogKeyDown}
        className="w-full max-w-md rounded-lg bg-white p-2 shadow-xl dark:bg-neutral-800"
        onClick={(event) => event.stopPropagation()}
      >
        <input
          ref={inputRef}
          value={query}
          onChange={(event) => {
            setQuery(event.target.value)
            setSelectedIndex(0)
          }}
          placeholder="Type a command…"
          aria-label="Command search"
          aria-activedescendant={filteredCommands[selectedIndex]?.id}
          className="w-full rounded border px-3 py-2 text-sm dark:border-neutral-600 dark:bg-neutral-700 dark:text-neutral-100"
        />
        <ul className="mt-2" role="listbox">
          {filteredCommands.length === 0 && (
            <li className="px-3 py-2 text-sm text-neutral-500">No matching commands</li>
          )}
          {filteredCommands.map((command, index) => (
            <li key={command.id} id={command.id} role="option" aria-selected={index === selectedIndex}>
              <button
                type="button"
                onClick={() => runCommand(command)}
                className={`w-full rounded px-3 py-2 text-left text-sm ${
                  index === selectedIndex
                    ? 'bg-neutral-100 dark:bg-neutral-700'
                    : 'hover:bg-neutral-100 dark:hover:bg-neutral-700'
                }`}
              >
                {command.label}
              </button>
            </li>
          ))}
        </ul>
      </div>
    </div>
  )
}
