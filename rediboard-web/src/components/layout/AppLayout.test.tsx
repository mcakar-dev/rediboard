import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import { useInstances } from '@/hooks/useInstances'
import { AppLayout } from './AppLayout'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

vi.mocked(useInstances).mockReturnValue({ data: [] } as unknown as ReturnType<typeof useInstances>)

describe('AppLayout', () => {
  it('given a routed child, when rendered, then composes header, sidebar, breadcrumb, outlet content, and status bar', () => {
    render(
      <MemoryRouter initialEntries={['/instances']}>
        <Routes>
          <Route element={<AppLayout />}>
            <Route path="instances" element={<div>Instances page content</div>} />
          </Route>
        </Routes>
      </MemoryRouter>,
    )

    expect(screen.getByRole('heading', { name: 'RediBoard' })).toBeInTheDocument()
    expect(screen.getByRole('navigation', { name: 'Main navigation' })).toBeInTheDocument()
    expect(screen.getByRole('navigation', { name: 'Breadcrumb' })).toBeInTheDocument()
    expect(screen.getByText('Instances page content')).toBeInTheDocument()
    expect(screen.getByText('0 instances configured')).toBeInTheDocument()
  })
})
