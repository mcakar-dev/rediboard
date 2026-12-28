import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import { useInstances } from '@/hooks/useInstances'
import { Breadcrumb } from './Breadcrumb'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Breadcrumb />
    </MemoryRouter>,
  )
}

describe('Breadcrumb', () => {
  beforeEach(() => {
    vi.mocked(useInstances).mockReturnValue({
      data: [
        {
          id: 'local-redis',
          name: 'Local Redis',
          host: 'localhost',
          port: 6379,
          status: 'CONNECTED',
          mode: 'STANDALONE',
          readOnly: false,
        } as InstanceSummary,
      ],
    } as unknown as ReturnType<typeof useInstances>)
  })

  it('givenRootPath_whenRendered_thenShowsOnlyHomeLink', () => {
    renderAt('/')

    expect(screen.getByRole('link', { name: 'Home' })).toHaveAttribute('href', '/')
    expect(screen.queryByText('Instances')).not.toBeInTheDocument()
  })

  it('givenKnownPathSegment_whenRendered_thenShowsHomeLinkAndCurrentPageAsNonNavigable', () => {
    renderAt('/instances')

    expect(screen.getByRole('link', { name: 'Home' })).toHaveAttribute('href', '/')
    const current = screen.getByText('Instances')
    expect(current).toHaveAttribute('aria-current', 'page')
    expect(screen.queryByRole('link', { name: 'Instances' })).not.toBeInTheDocument()
  })

  it('givenUnknownPathSegment_whenRendered_thenFallsBackToRawSegmentText', () => {
    renderAt('/unknown-section')

    expect(screen.getByText('unknown-section')).toBeInTheDocument()
  })

  it('givenNestedKnownInstanceRoute_whenRendered_thenResolvesInstanceNameOmitsDatabasesAndShowsDbBadge', () => {
    renderAt('/instances/local-redis/databases/2/cli')

    expect(screen.getByRole('link', { name: 'Instances' })).toHaveAttribute('href', '/instances')
    expect(screen.getByText('Local Redis')).toBeInTheDocument()
    expect(screen.queryByText('local-redis')).not.toBeInTheDocument()
    expect(screen.queryByText('Databases')).not.toBeInTheDocument()
    expect(screen.getByText('DB 2')).toBeInTheDocument()
    expect(screen.getByText('CLI Console')).toHaveAttribute('aria-current', 'page')
  })

  it('givenUnknownInstanceIdWithSpaces_whenRendered_thenFallsBackToDecodedSegment', () => {
    renderAt('/instances/other%20redis/databases/0/keys')

    expect(screen.getByText('other redis')).toBeInTheDocument()
    expect(screen.getByText('DB 0')).toBeInTheDocument()
    expect(screen.getByText('Keys')).toHaveAttribute('aria-current', 'page')
  })

  it('givenMalformedPercentEncoding_whenRendered_thenFallsBackToRawSegment', () => {
    renderAt('/instances/%E0%A4%A/dashboard')

    expect(screen.getByText('%E0%A4%A')).toBeInTheDocument()
    expect(screen.getByText('Dashboard')).toHaveAttribute('aria-current', 'page')
  })
})
