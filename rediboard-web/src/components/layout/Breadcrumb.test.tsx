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
  it('given the root path, when rendered, then shows only a Home link', () => {
    renderAt('/')

    expect(screen.getByRole('link', { name: 'Home' })).toHaveAttribute('href', '/')
    expect(screen.queryByText('Instances')).not.toBeInTheDocument()
  })

  it('given a known path segment, when rendered, then shows a Home link and the current page as non-navigable', () => {
    renderAt('/instances')

    expect(screen.getByRole('link', { name: 'Home' })).toHaveAttribute('href', '/')
    const current = screen.getByText('Instances')
    expect(current).toHaveAttribute('aria-current', 'page')
    expect(screen.queryByRole('link', { name: 'Instances' })).not.toBeInTheDocument()
  })

  it('given an unknown path segment, when rendered, then falls back to the raw segment text', () => {
    renderAt('/unknown-section')

    expect(screen.getByText('unknown-section')).toBeInTheDocument()
  })

  it('given a nested path, when rendered, then intermediate segments are navigable links', () => {
    renderAt('/instances/local-redis')

    expect(screen.getByRole('link', { name: 'Instances' })).toHaveAttribute('href', '/instances')
    expect(screen.getByText('local-redis')).toHaveAttribute('aria-current', 'page')
  })
})
