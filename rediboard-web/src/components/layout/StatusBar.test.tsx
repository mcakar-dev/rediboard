import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import type { InstanceSummary } from '@/api/types'
import { useInstances } from '@/hooks/useInstances'
import { StatusBar } from './StatusBar'

vi.mock('@/hooks/useInstances', () => ({
  useInstances: vi.fn(),
}))

const mockedUseInstances = vi.mocked(useInstances)

describe('StatusBar', () => {
  it('givenInstancesAreLoading_whenRendered_thenShowsLoadingMessageInsteadOfZero', () => {
    mockedUseInstances.mockReturnValue({
      data: undefined,
      isLoading: true,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('Loading instances…')).toBeInTheDocument()
    expect(screen.queryByText('0 instances configured')).not.toBeInTheDocument()
  })

  it('givenInstancesRequestFailed_whenRendered_thenShowsErrorMessageInsteadOfZero', () => {
    mockedUseInstances.mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: true,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('Unable to load instance status')).toBeInTheDocument()
    expect(screen.queryByText('0 instances configured')).not.toBeInTheDocument()
  })

  it('givenNoInstancesConfigured_whenRendered_thenShowsZeroInstances', () => {
    mockedUseInstances.mockReturnValue({
      data: [],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('0 instances configured')).toBeInTheDocument()
  })

  it('givenUndefinedDataWithoutLoadingOrError_whenRendered_thenFallsBackToZeroInstances', () => {
    mockedUseInstances.mockReturnValue({
      data: undefined,
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('0 instances configured')).toBeInTheDocument()
  })

  it('givenSingleInstance_whenRendered_thenUsesSingularForm', () => {
    mockedUseInstances.mockReturnValue({
      data: [{ id: 'a' } as InstanceSummary],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('1 instance configured')).toBeInTheDocument()
  })

  it('givenMultipleInstances_whenRendered_thenUsesPluralForm', () => {
    mockedUseInstances.mockReturnValue({
      data: [{ id: 'a' } as InstanceSummary, { id: 'b' } as InstanceSummary],
      isLoading: false,
      isError: false,
    } as unknown as ReturnType<typeof useInstances>)

    render(<StatusBar />)

    expect(screen.getByText('2 instances configured')).toBeInTheDocument()
  })
})
