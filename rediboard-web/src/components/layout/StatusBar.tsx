import { useInstances } from '@/hooks/useInstances'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import { getStatusDotClass } from '@/lib/badgeStyles'
import { useInstanceStore } from '@/stores/instanceStore'

const GITHUB_REPO_URL = 'https://github.com/mcakar-dev/rediboard'
const GITHUB_ISSUES_URL = 'https://github.com/mcakar-dev/rediboard/issues'

export function StatusBar() {
  const { data, isLoading, isError } = useInstances()
  const { data: systemConfig } = useSystemConfig()
  const activeInstanceId = useInstanceStore((state) => state.activeInstanceId)
  const activeDatabase = useInstanceStore((state) => state.activeDatabase)

  const count = data?.length ?? 0
  const version = typeof systemConfig?.version === 'string' ? systemConfig.version.trim() : ''
  const activeInstance = data?.find((instance) => instance.id === activeInstanceId)

  let statusContent: string
  let statusClassName = ''
  if (isLoading) {
    statusContent = 'Loading instances…'
  } else if (isError) {
    statusContent = 'Unable to load instance status'
    statusClassName = 'text-red-500 dark:text-red-400'
  } else {
    statusContent = `${count} instance${count === 1 ? '' : 's'} configured`
  }

  return (
    <footer className="flex shrink-0 items-center justify-between gap-4 border-t border-neutral-200 bg-white px-4 py-1.5 text-xs text-neutral-500 dark:border-neutral-800 dark:bg-neutral-900 dark:text-neutral-400">
      <div className="flex min-w-0 items-center gap-2.5">
        <span className={statusClassName}>{statusContent}</span>
        {activeInstance && (
          <>
            <span aria-hidden="true" className="hidden text-neutral-300 sm:inline dark:text-neutral-700">
              ·
            </span>
            <span className="hidden min-w-0 items-center gap-1.5 truncate sm:inline-flex">
              <span
                aria-hidden="true"
                className={`h-1.5 w-1.5 shrink-0 rounded-full ${getStatusDotClass(activeInstance.status)}`}
              />
              <span className="font-medium text-neutral-700 dark:text-neutral-300">
                {activeInstance.name}
              </span>
              <span className="font-mono text-[11px]">
                {`(${activeInstance.host}:${activeInstance.port} · DB ${activeDatabase})`}
              </span>
            </span>
          </>
        )}
      </div>

      <div className="flex shrink-0 items-center gap-2">
        {version ? (
          <>
            <span className="font-mono">v{version}</span>
            <span aria-hidden="true">·</span>
          </>
        ) : null}
        <a
          href={GITHUB_REPO_URL}
          target="_blank"
          rel="noopener noreferrer"
          className="hover:text-neutral-700 hover:underline dark:hover:text-neutral-200"
        >
          GitHub
        </a>
        <span aria-hidden="true">·</span>
        <a
          href={GITHUB_ISSUES_URL}
          target="_blank"
          rel="noopener noreferrer"
          className="hover:text-neutral-700 hover:underline dark:hover:text-neutral-200"
        >
          Issues
        </a>
      </div>
    </footer>
  )
}
