import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import { useInstances } from '@/hooks/useInstances'
import { InstancesList } from './InstancesList'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

describe('InstancesList', () => {
  it('given instances are loading, when rendered, then shows a loading message', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
    } as ReturnType<typeof useInstances>)

    render(<InstancesList />)

    expect(screen.getByText('Loading instances…')).toBeInTheDocument()
  })

  it('given the instances request failed, when rendered, then shows an error message', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: true,
    } as ReturnType<typeof useInstances>)

    render(<InstancesList />)

    expect(screen.getByRole('alert')).toHaveTextContent('Failed to load instances.')
  })

  it('given instances are loaded, when rendered, then lists every column value for each instance', () => {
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
        {
          id: 'read-only-redis',
          name: 'Read-Only Redis',
          host: 'replica.local',
          port: 6380,
          status: 'CONNECTED',
          mode: 'STANDALONE',
          readOnly: true,
        },
      ],
      isLoading: false,
      isError: false,
    } as ReturnType<typeof useInstances>)

    render(<InstancesList />)

    expect(screen.getByRole('columnheader', { name: 'Name' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Host' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Port' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Mode' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Read-Only' })).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: 'Status' })).toBeInTheDocument()

    expect(screen.getByText('Local Redis')).toBeInTheDocument()
    expect(screen.getByText('localhost')).toBeInTheDocument()
    expect(screen.getByText('6379')).toBeInTheDocument()
    expect(screen.getByText('No')).toBeInTheDocument()

    expect(screen.getByText('Read-Only Redis')).toBeInTheDocument()
    expect(screen.getByText('replica.local')).toBeInTheDocument()
    expect(screen.getByText('6380')).toBeInTheDocument()
    expect(screen.getByText('Yes')).toBeInTheDocument()

    expect(screen.getAllByText('STANDALONE')).toHaveLength(2)
    expect(screen.getAllByText('CONNECTED')).toHaveLength(2)
  })

  it('given no instances are configured, when rendered, then shows an empty state message', () => {
    vi.mocked(useInstances).mockReturnValue({
      data: [] as InstanceSummary[],
      isLoading: false,
      isError: false,
    } as ReturnType<typeof useInstances>)

    render(<InstancesList />)

    expect(screen.getByText('No instances configured.')).toBeInTheDocument()
  })
})
