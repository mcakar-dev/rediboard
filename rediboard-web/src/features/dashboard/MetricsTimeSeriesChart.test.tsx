import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { MetricsTimeSeriesChart } from './MetricsTimeSeriesChart'

describe('MetricsTimeSeriesChart', () => {
  it('givenEmptyPoints_whenRendered_thenShowsWaitingPlaceholder', () => {
    render(
      <MetricsTimeSeriesChart
        title="Throughput (Ops/sec)"
        subtitle="Instantaneous commands per second"
        points={[]}
        strokeClassName="stroke-emerald-600"
        fillClassName="fill-emerald-500/10"
        formatValue={(val) => `${val} ops/s`}
      />,
    )

    expect(screen.getByText('Throughput (Ops/sec)')).toBeInTheDocument()
    expect(screen.getByText('Waiting for live metrics stream…')).toBeInTheDocument()
    expect(screen.queryByRole('img')).not.toBeInTheDocument()
  })

  it('givenSingleAndMultiplePoints_whenHovered_thenUpdatesHeaderReadoutAndRestoresOnLeave', () => {
    const { rerender } = render(
      <MetricsTimeSeriesChart
        title="Throughput (Ops/sec)"
        subtitle="Instantaneous commands per second"
        points={[{ timestamp: 'invalid-ts', value: 120 }]}
        strokeClassName="stroke-emerald-600"
        fillClassName="fill-emerald-500/10"
        formatValue={(val) => `${val} ops/s`}
      />,
    )

    const singleSvg = screen.getByRole('img', { name: 'Throughput (Ops/sec) time series chart' })
    expect(screen.getByText('120 ops/s')).toBeInTheDocument()
    expect(screen.getByText('Min 120 ops/s · Max 120 ops/s')).toBeInTheDocument()
    fireEvent.mouseMove(singleSvg, { clientX: 100 })
    expect(screen.getByText('@ invalid-ts')).toBeInTheDocument()
    fireEvent.mouseLeave(singleSvg)

    rerender(
      <MetricsTimeSeriesChart
        title="Throughput (Ops/sec)"
        subtitle="Instantaneous commands per second"
        points={[
          { timestamp: '2026-11-04T19:00:00Z', value: 100 },
          { timestamp: '2026-11-04T19:00:02Z', value: 250 },
          { timestamp: '2026-11-04T19:00:04Z', value: 180 },
        ]}
        strokeClassName="stroke-emerald-600"
        fillClassName="fill-emerald-500/10"
        formatValue={(val) => `${val} ops/s`}
      />,
    )

    const svg = screen.getByRole('img', { name: 'Throughput (Ops/sec) time series chart' })
    vi.spyOn(svg, 'getBoundingClientRect').mockReturnValue({
      left: 0,
      width: 200,
      top: 0,
      height: 100,
      right: 200,
      bottom: 100,
      x: 0,
      y: 0,
      toJSON: () => ({}),
    })

    expect(screen.getByText('180 ops/s')).toBeInTheDocument()
    expect(screen.getByText('Min 100 ops/s · Max 250 ops/s')).toBeInTheDocument()
    expect(screen.getByText('19:00:00')).toBeInTheDocument()
    expect(screen.getByText('19:00:04')).toBeInTheDocument()

    fireEvent.mouseMove(svg, { clientX: 100 })
    expect(screen.getByText('250 ops/s')).toBeInTheDocument()
    expect(screen.getByText('@ 19:00:02')).toBeInTheDocument()

    fireEvent.mouseLeave(svg)
    expect(screen.getByText('180 ops/s')).toBeInTheDocument()
  })
})
