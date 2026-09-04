# ADR-006: UI Library — Shadcn/ui + Tailwind CSS

## Status
Superseded by [ADR-012](012-hand-built-tailwind-components.md) — Shadcn/ui was never actually adopted; components are hand-built with Tailwind CSS directly

Key requirements for the UI library:
- Dense data tables (key browser, monitoring dashboards)
- Dark and light themes
- Customizable styling
- Modern, professional appearance
- Good performance with large datasets

Monolithic enterprise component libraries were evaluated but rejected due to heavy bundle sizes, opinionated styling that fights customization, and misalignment with modern React patterns.

## Decision
Use **Shadcn/ui** with **Tailwind CSS** as the UI foundation.

## Rationale
1. **Full Customization**: Shadcn/ui components are copied into the project source — every aspect can be modified without fighting library internals
2. **Lightweight**: No monolithic CSS bundle; Tailwind CSS generates only the classes that are used
3. **Modern Design**: Shadcn/ui produces a clean, modern aesthetic that aligns with contemporary developer tools
4. **Radix UI Primitives**: Built on Radix UI, which provides accessible, unstyled primitives — the best foundation for custom components
5. **Community Momentum**: Shadcn/ui has become the de facto standard for new React projects (2024-2026)
6. **Tailwind Ecosystem**: Tailwind CSS has rich tooling (VS Code extension, Prettier plugin, responsive utilities)
7. **No Lock-in**: Since components are source-owned, there is no dependency on a third-party library's release cycle or breaking changes

## Consequences
- **Component Assembly**: Components must be individually installed (`npx shadcn-ui add button`, etc.) rather than imported from a single package
- **Custom Table**: TanStack Table + Shadcn styling requires manual assembly — no out-of-the-box complex data table component
- **Design System**: The team must establish its own design system (spacing, colors, typography) using Tailwind configuration
- **Accessibility**: Radix UI primitives provide good baseline accessibility, but custom components need manual ARIA attention
