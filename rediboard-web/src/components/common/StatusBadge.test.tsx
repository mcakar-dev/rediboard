import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import type { ConnectionStatus } from '@/api/types'
import { StatusBadge } from './StatusBadge'

describe('StatusBadge', () => {
  it.each([
    ['CONNECTED', 'bg-green-100'],
    ['DISCONNECTED', 'bg-gray-100'],
    ['ERROR', 'bg-red-100'],
  ] as const)('given status %s, when rendered, then shows the matching badge style', (status, expectedClass) => {
    render(<StatusBadge status={status} />)

    const badge = screen.getByText(status)
    expect(badge).toHaveClass(expectedClass)
  })

  it('given a status unknown to the frontend, when rendered, then falls back to the default style', () => {
    render(<StatusBadge status={'UNKNOWN' as ConnectionStatus} />)

    expect(screen.getByText('UNKNOWN')).toHaveClass('bg-gray-100')
  })
})

