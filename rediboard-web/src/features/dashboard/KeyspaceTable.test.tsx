import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import { KeyspaceTable } from './KeyspaceTable'

describe('KeyspaceTable', () => {
  it('givenEmptyKeyspace_whenRendered_thenShowsEmptyMessage', () => {
    render(
      <MemoryRouter>
        <KeyspaceTable instanceId="local-redis" keyspace={{}} />
      </MemoryRouter>,
    )

    expect(screen.getByText('No populated databases reported in keyspace.')).toBeInTheDocument()
  })

  it('givenPopulatedDatabases_whenRendered_thenSortsByDbIndexAndLinksToKeyBrowser', () => {
    render(
      <MemoryRouter>
        <KeyspaceTable
          instanceId="local-redis"
          keyspace={{
            db2: { keys: 40, expires: 5, avgTtl: 1200 },
            db0: { keys: 1500, expires: 200, avgTtl: 3600 },
            custom: { keys: 10, expires: 0, avgTtl: 0 },
          }}
        />
      </MemoryRouter>,
    )

    expect(screen.getByText('DB0')).toBeInTheDocument()
    expect(screen.getByText('DB2')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Browse DB0 →' })).toHaveAttribute(
      'href',
      '/instances/local-redis/databases/0/keys',
    )
    expect(screen.getByRole('link', { name: 'Browse DB2 →' })).toHaveAttribute(
      'href',
      '/instances/local-redis/databases/2/keys',
    )
  })
})
