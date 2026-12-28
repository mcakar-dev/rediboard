import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import { useInstances } from '@/hooks/useInstances'
import { useSystemConfig } from '@/hooks/useSystemConfig'
import { AppLayout } from './AppLayout'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

vi.mock('@/hooks/useSystemConfig', () => ({
  useSystemConfig: vi.fn(),
}))

vi.mocked(useInstances).mockReturnValue({ data: [] } as unknown as ReturnType<typeof useInstances>)
vi.mocked(useSystemConfig).mockReturnValue({
  data: { cliEnabled: true, version: '0.1.1' },
  isError: false,
} as unknown as ReturnType<typeof useSystemConfig>)

describe('AppLayout', () => {
  it('givenRoutedChild_whenRendered_thenComposesHeaderSidebarBreadcrumbOutletContentAndStatusBar', () => {
    const queryClient = new QueryClient()
    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={['/instances']}>
          <Routes>
            <Route element={<AppLayout />}>
              <Route path="instances" element={<div>Instances page content</div>} />
            </Route>
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    )

    expect(screen.getByRole('heading', { name: 'RediBoard' })).toBeInTheDocument()
    expect(screen.getByRole('navigation', { name: 'Main navigation' })).toBeInTheDocument()
    expect(screen.getByRole('navigation', { name: 'Breadcrumb' })).toBeInTheDocument()
    expect(screen.getByText('Instances page content')).toBeInTheDocument()
    expect(screen.getByText('0 instances configured')).toBeInTheDocument()
  })
})
