import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import { Breadcrumb } from './Breadcrumb'

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Breadcrumb />
    </MemoryRouter>,
  )
}

describe('Breadcrumb', () => {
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

  it('givenNestedPath_whenRendered_thenOnlyValidRoutesAreLinksAndSegmentsDecodeSafely', () => {
    renderAt('/instances/local%20redis/databases/0/cli')

    expect(screen.getByRole('link', { name: 'Instances' })).toHaveAttribute('href', '/instances')
    expect(screen.queryByRole('link', { name: 'local redis' })).not.toBeInTheDocument()
    expect(screen.getByText('local redis')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Databases' })).not.toBeInTheDocument()
    expect(screen.getByText('Databases')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: '0' })).not.toBeInTheDocument()
    expect(screen.getByText('0')).toBeInTheDocument()
    expect(screen.getByText('CLI Console')).toHaveAttribute('aria-current', 'page')
  })

  it('givenMalformedPercentEncoding_whenRendered_thenFallsBackToRawSegment', () => {
    renderAt('/instances/%E0%A4%A/dashboard')

    expect(screen.getByText('%E0%A4%A')).toBeInTheDocument()
    expect(screen.getByText('Dashboard')).toHaveAttribute('aria-current', 'page')
  })
})
