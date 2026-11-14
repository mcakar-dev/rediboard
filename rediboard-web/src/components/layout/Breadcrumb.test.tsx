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

  it('givenNestedPath_whenRendered_thenIntermediateSegmentsAreNavigableLinks', () => {
    renderAt('/instances/local-redis/databases/0/cli')

    expect(screen.getByRole('link', { name: 'Instances' })).toHaveAttribute('href', '/instances')
    expect(screen.getByRole('link', { name: 'Databases' })).toHaveAttribute(
      'href',
      '/instances/local-redis/databases',
    )
    expect(screen.getByText('CLI Console')).toHaveAttribute('aria-current', 'page')
  })
})
