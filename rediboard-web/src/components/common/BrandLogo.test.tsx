import { render } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { BrandLogo } from './BrandLogo'

describe('BrandLogo', () => {
  it('givenDefaultProps_whenRendered_thenRendersDecorativeSvgWithDefaultSize', () => {
    const { container } = render(<BrandLogo />)

    const svg = container.querySelector('svg')
    expect(svg).toBeInTheDocument()
    expect(svg).toHaveAttribute('aria-hidden', 'true')
    expect(svg).toHaveClass('h-6', 'w-6')
  })

  it('givenCustomClassName_whenRendered_thenAppliesCustomClassName', () => {
    const { container } = render(<BrandLogo className="h-8 w-8" />)

    expect(container.querySelector('svg')).toHaveClass('h-8', 'w-8')
  })
})
