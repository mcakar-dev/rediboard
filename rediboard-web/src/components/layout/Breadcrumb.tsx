import { ChevronRight } from 'lucide-react'
import { Link, useLocation } from 'react-router-dom'
import { useInstances } from '@/hooks/useInstances'

const SEGMENT_LABELS: Record<string, string> = {
  instances: 'Instances',
  keys: 'Keys',
  cli: 'CLI Console',
  dashboard: 'Dashboard',
  views: 'Saved Views',
}

const VALID_NAVIGABLE_PATHS = new Set(['/instances', '/keys', '/cli', '/dashboard', '/views'])
const VALID_NESTED_PATH_PATTERNS = [
  /^\/instances\/[^/]+\/dashboard$/,
  /^\/instances\/[^/]+\/databases\/\d+\/(keys|cli)$/,
]

function safeDecodeSegment(segment: string): string {
  try {
    return decodeURIComponent(segment)
  } catch {
    return segment
  }
}

function isNavigableRoute(path: string): boolean {
  return (
    VALID_NAVIGABLE_PATHS.has(path) ||
    VALID_NESTED_PATH_PATTERNS.some((pattern) => pattern.test(path))
  )
}

interface BreadcrumbCrumb {
  key: string
  label: string
  path: string
  navigable: boolean
  isDatabaseBadge?: boolean
}

export function Breadcrumb() {
  const location = useLocation()
  const { data: instances } = useInstances()
  const segments = location.pathname.split('/').filter(Boolean)

  const crumbs: BreadcrumbCrumb[] = []
  for (let index = 0; index < segments.length; index += 1) {
    const segment = segments[index]
    const path = `/${segments.slice(0, index + 1).join('/')}`

    if (segment === 'databases' && segments[index - 2] === 'instances') {
      continue
    }

    const decodedSegment = safeDecodeSegment(segment)
    const isInstanceSegment = segments[index - 1] === 'instances'
    const isDatabaseIndex = segments[index - 1] === 'databases' && /^\d+$/.test(segment)

    let label = SEGMENT_LABELS[segment] ?? decodedSegment
    if (isInstanceSegment) {
      const matched = instances?.find(
        (instance) => instance.id === decodedSegment || instance.id === segment,
      )
      label = matched ? matched.name : decodedSegment
    } else if (isDatabaseIndex) {
      label = `DB ${segment}`
    }

    crumbs.push({
      key: path,
      label,
      path,
      navigable: isNavigableRoute(path),
      isDatabaseBadge: isDatabaseIndex,
    })
  }

  return (
    <nav
      aria-label="Breadcrumb"
      className="px-4 py-2 text-xs text-neutral-500 dark:text-neutral-400"
    >
      <ol className="flex flex-wrap items-center gap-1">
        <li>
          <Link to="/" className="hover:text-neutral-900 dark:hover:text-neutral-100">
            Home
          </Link>
        </li>
        {crumbs.map((crumb, index) => {
          const isLast = index === crumbs.length - 1
          return (
            <li key={crumb.key} className="flex items-center gap-1">
              <ChevronRight aria-hidden="true" className="h-3 w-3 text-neutral-400" />
              {crumb.isDatabaseBadge ? (
                <span className="rounded bg-neutral-200/70 px-1.5 py-0.5 font-mono text-[10px] font-semibold text-neutral-700 dark:bg-neutral-800 dark:text-neutral-300">
                  {crumb.label}
                </span>
              ) : isLast ? (
                <span
                  aria-current="page"
                  className="font-medium text-neutral-900 dark:text-neutral-100"
                >
                  {crumb.label}
                </span>
              ) : crumb.navigable ? (
                <Link to={crumb.path} className="hover:text-neutral-900 dark:hover:text-neutral-100">
                  {crumb.label}
                </Link>
              ) : (
                <span>{crumb.label}</span>
              )}
            </li>
          )
        })}
      </ol>
    </nav>
  )
}
