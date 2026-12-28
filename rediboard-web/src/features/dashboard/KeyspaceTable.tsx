import { Link } from 'react-router-dom'
import type { KeyspaceDatabaseStats } from '@/api/types'

export interface KeyspaceTableProps {
  instanceId: string
  keyspace: Record<string, KeyspaceDatabaseStats>
}

const DB_PREFIX_REGEX = /^db(\d+)$/

function parseDatabaseIndex(dbName: string): number {
  const match = DB_PREFIX_REGEX.exec(dbName)
  return match ? Number(match[1]) : 0
}

export function KeyspaceTable({ instanceId, keyspace }: KeyspaceTableProps) {
  const entries = Object.entries(keyspace).sort(
    ([left], [right]) => parseDatabaseIndex(left) - parseDatabaseIndex(right),
  )

  return (
    <section
      aria-label="Database Keyspace Breakdown"
      className="rounded-lg border bg-white p-4 shadow-xs dark:border-neutral-700 dark:bg-neutral-900"
    >
      <div className="mb-3">
        <h3 className="text-sm font-semibold text-neutral-900 dark:text-neutral-100">
          Database Keyspace Breakdown
        </h3>
        <p className="text-xs text-neutral-500 dark:text-neutral-400">
          Populated logical databases reported by Redis INFO keyspace
        </p>
      </div>

      {entries.length === 0 ? (
        <p className="py-4 text-center text-sm text-neutral-500 dark:text-neutral-400">
          No populated databases reported in keyspace.
        </p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-left text-sm">
            <thead>
              <tr className="border-b text-xs uppercase text-neutral-500 dark:border-neutral-700 dark:text-neutral-400">
                <th className="whitespace-nowrap py-2 pr-4 font-medium">Database</th>
                <th className="whitespace-nowrap py-2 pr-4 font-medium">Total Keys</th>
                <th className="whitespace-nowrap py-2 pr-4 font-medium">Keys with TTL</th>
                <th className="whitespace-nowrap py-2 pr-4 font-medium">Avg TTL (ms)</th>
                <th className="whitespace-nowrap py-2 text-right font-medium">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y dark:divide-neutral-800">
              {entries.map(([dbName, stats]) => {
                const dbIndex = parseDatabaseIndex(dbName)
                const keysPath = `/instances/${encodeURIComponent(instanceId)}/databases/${dbIndex}/keys`
                return (
                  <tr key={dbName} className="hover:bg-neutral-50 dark:hover:bg-neutral-800/50">
                    <td className="py-2.5 pr-4 font-mono font-medium text-neutral-900 dark:text-neutral-100">
                      {dbName.toUpperCase()}
                    </td>
                    <td className="py-2.5 pr-4 font-mono text-neutral-700 dark:text-neutral-300">
                      {stats.keys.toLocaleString()}
                    </td>
                    <td className="py-2.5 pr-4 font-mono text-neutral-700 dark:text-neutral-300">
                      {stats.expires.toLocaleString()}
                    </td>
                    <td className="py-2.5 pr-4 font-mono text-neutral-700 dark:text-neutral-300">
                      {stats.avgTtl.toLocaleString()}
                    </td>
                    <td className="whitespace-nowrap py-2.5 text-right">
                      <Link
                        to={keysPath}
                        className="text-xs font-medium text-blue-600 hover:underline dark:text-blue-400"
                      >
                        Browse {dbName.toUpperCase()} →
                      </Link>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
