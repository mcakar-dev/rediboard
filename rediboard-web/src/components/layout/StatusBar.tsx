import { useInstances } from '@/hooks/useInstances'

export function StatusBar() {
  const { data, isLoading, isError } = useInstances()

  if (isLoading) {
    return (
      <footer className="border-t px-4 py-1.5 text-xs text-neutral-500 dark:border-neutral-700 dark:text-neutral-400">
        Loading instances…
      </footer>
    )
  }

  if (isError) {
    return (
      <footer className="border-t px-4 py-1.5 text-xs text-red-500 dark:border-neutral-700 dark:text-red-400">
        Unable to load instance status
      </footer>
    )
  }

  const count = data?.length ?? 0

  return (
    <footer className="border-t px-4 py-1.5 text-xs text-neutral-500 dark:border-neutral-700 dark:text-neutral-400">
      {count} instance{count === 1 ? '' : 's'} configured
    </footer>
  )
}
