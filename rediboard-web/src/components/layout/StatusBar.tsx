import { useInstances } from '@/hooks/useInstances'
import { useSystemConfig } from '@/hooks/useSystemConfig'

const GITHUB_REPO_URL = 'https://github.com/mcakar-dev/rediboard'
const GITHUB_ISSUES_URL = 'https://github.com/mcakar-dev/rediboard/issues'

export function StatusBar() {
  const { data, isLoading, isError } = useInstances()
  const { data: systemConfig } = useSystemConfig()

  const count = data?.length ?? 0
  const version = typeof systemConfig?.version === 'string' ? systemConfig.version.trim() : ''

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
    <footer className="flex items-center justify-between gap-4 border-t px-4 py-1.5 text-xs text-neutral-500 dark:border-neutral-700 dark:text-neutral-400">
      <span className={statusClassName}>{statusContent}</span>
      <div className="flex items-center gap-2">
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
