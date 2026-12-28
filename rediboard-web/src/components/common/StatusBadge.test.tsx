import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import type { ConnectionStatus } from '@/api/types'
import { getStatusDotClass } from '@/lib/badgeStyles'
import { StatusBadge } from './StatusBadge'

describe('StatusBadge', () => {
  it.each([
    ['CONNECTED', 'bg-emerald-50', 'bg-emerald-500'],
    ['DISCONNECTED', 'bg-neutral-100', 'bg-neutral-400'],
    ['ERROR', 'bg-red-50', 'bg-red-500'],
  ] as const)(
    'given status %s, when rendered, then shows the matching badge and dot style',
    (status, expectedBadgeClass, expectedDotClass) => {
      render(<StatusBadge status={status} />)

      const label = screen.getByText(status)
      expect(label.parentElement).toHaveClass(expectedBadgeClass)
      expect(getStatusDotClass(status)).toBe(expectedDotClass)
    },
  )

  it('given a status unknown to the frontend, when rendered, then falls back to the default style', () => {
    render(<StatusBadge status={'UNKNOWN' as ConnectionStatus} />)

    expect(screen.getByText('UNKNOWN').parentElement).toHaveClass('bg-neutral-100')
    expect(getStatusDotClass('UNKNOWN' as ConnectionStatus)).toBe('bg-neutral-400')
  })

  it('given latencyMs, when rendered, then displays latency alongside status', () => {
    render(<StatusBadge status="CONNECTED" latencyMs={4} />)

    expect(screen.getByText('CONNECTED')).toBeInTheDocument()
    expect(screen.getByText('· 4ms')).toBeInTheDocument()
  })
})
