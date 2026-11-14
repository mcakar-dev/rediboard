import { Link, useLocation } from 'react-router-dom'

const SEGMENT_LABELS: Record<string, string> = {
  instances: 'Instances',
  databases: 'Databases',
  keys: 'Keys',
  cli: 'CLI Console',
  dashboard: 'Dashboard',
  views: 'Saved Views',
}

export function Breadcrumb() {
  const location = useLocation()
  const segments = location.pathname.split('/').filter(Boolean)

  return (
    <nav aria-label="Breadcrumb" className="px-4 py-2 text-sm text-neutral-500 dark:text-neutral-400">
      <ol className="flex items-center gap-1">
        <li>
          <Link to="/" className="hover:text-neutral-900 dark:hover:text-neutral-100">
            Home
          </Link>
        </li>
        {segments.map((segment, index) => {
          const isLast = index === segments.length - 1
          const path = `/${segments.slice(0, index + 1).join('/')}`
          const label = SEGMENT_LABELS[segment] ?? segment

          return (
            <li key={path} className="flex items-center gap-1">
              <span aria-hidden="true">/</span>
              {isLast ? (
                <span aria-current="page" className="font-medium text-neutral-900 dark:text-neutral-100">
                  {label}
                </span>
              ) : (
                <Link to={path} className="hover:text-neutral-900 dark:hover:text-neutral-100">
                  {label}
                </Link>
              )}
            </li>
          )
        })}
      </ol>
    </nav>
  )
}
