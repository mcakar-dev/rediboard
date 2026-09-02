import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import type { ReactNode } from 'react'
import { describe, expect, it, vi } from 'vitest'
import { useInstances } from '@/hooks/useInstances'
import { InstancesList } from './InstancesList'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

function renderWithClient(children: ReactNode) {
  const queryClient = new QueryClient()
  return render(<QueryClientProvider client={queryClient}>{children}</QueryClientProvider>)
}

describe('InstancesList', () => {
  it('given instances are loading, when rendered, then shows a loading message', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
    } as ReturnType<typeof useInstances>)

    renderWithClient(<InstancesList />)

    expect(screen.getByText('Loading instances…')).toBeInTheDocument()
  });

  it('given the instances request failed, when rendered, then shows an error message', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: true,
    } as ReturnType<typeof useInstances>)

    renderWithClient(<InstancesList />)

    expect(screen.getByRole('alert')).toHaveTextContent('Failed to load instances.')
  });

  it('given instances are loaded, when rendered, then lists each instance name and status', () => {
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
        },
      ],
      isLoading: false,
      isError: false,
    } as ReturnType<typeof useInstances>);

    renderWithClient(<InstancesList />)

    expect(screen.getByText('Local Redis')).toBeInTheDocument()
    expect(screen.getByText('CONNECTED')).toBeInTheDocument()
  });
})
