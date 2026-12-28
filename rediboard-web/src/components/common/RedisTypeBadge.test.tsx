import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { getRedisTypeBadgeClasses } from '@/lib/badgeStyles'
import { RedisTypeBadge } from './RedisTypeBadge'

describe('RedisTypeBadge', () => {
  it.each([
    ['string', 'bg-emerald-50'],
    ['hash', 'bg-blue-50'],
    ['list', 'bg-amber-50'],
    ['set', 'bg-violet-50'],
    ['zset', 'bg-rose-50'],
    ['stream', 'bg-cyan-50'],
    ['HASH', 'bg-blue-50'],
  ] as const)('givenType %s_whenRendered_thenAppliesDistinctColorStyle', (type, expectedClass) => {
    render(<RedisTypeBadge type={type} />)

    expect(screen.getByText(type)).toHaveClass(expectedClass)
    expect(getRedisTypeBadgeClasses(type)).toContain(expectedClass)
  })

  it('givenUnknownType_whenRendered_thenFallsBackToNeutralStyle', () => {
    render(<RedisTypeBadge type="rejson" className="ml-2" />)

    const badge = screen.getByText('rejson')
    expect(badge).toHaveClass('bg-neutral-100', 'ml-2')
  })
})
