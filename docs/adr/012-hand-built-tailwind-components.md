# ADR-012: Hand-Built Tailwind Components (Supersedes ADR-006)

## Status
Accepted — supersedes [ADR-006](006-ui-library.md) (Amended 2026-12-11 — Phase 1 MVP shipped with hand-built Tailwind & built-in `DataTable` virtualization)

## Context
[ADR-006](006-ui-library.md) chose Shadcn/ui (Radix UI primitives, source-owned components copied in via `npx shadcn-ui add`) as the UI component foundation.

When the UI Shell (app layout, sidebar, breadcrumb, theme toggle, toasts, confirmation dialogs, command palette) was actually built, Shadcn/ui was never installed — no `components.json`, no Radix UI/`class-variance-authority`/`clsx`/`tailwind-merge` dependencies were added, and no component was copied in via the Shadcn CLI. Every component (`Header`, `Sidebar`, `Breadcrumb`, `StatusBar`, `AppLayout`, `ConfirmDialog`, `ToastContainer`, `CommandPalette`) was instead written directly with plain Tailwind CSS utility classes and native HTML elements (e.g. `<dialog>` for `ConfirmDialog`, driven by a small `syncDialogOpenState`/`isClickOutsideDialog` helper in `lib/dialog.ts`), with accessibility (`aria-*` attributes, keyboard navigation, focus trapping) implemented by hand rather than inherited from Radix primitives.

This happened because the UI surface built so far (layout chrome, a data table, a handful of dialogs/toasts) is small and Radix's primitive-per-behavior model (`Dialog`, `Popover`, `DropdownMenu`, etc.) didn't yet justify the extra dependency and setup step for what a dozen lines of Tailwind + native HTML elements could do directly.

## Decision
Continue building UI components by hand with Tailwind CSS utility classes and native HTML elements/ARIA attributes, without adopting Shadcn/ui or Radix UI at this time.

## Rationale
- The component set built so far is small and none of it needed Radix's more complex behaviors (e.g. `Popover` positioning, `DropdownMenu` submenus) — native `<dialog>` plus manual keyboard handling covered every case (`ConfirmDialog`, `CommandPalette`) with less code than wiring up Radix primitives plus Shadcn's copy-in step would have required
- Avoids adding a dependency (and the Shadcn CLI/`components.json` setup step) before there's a concrete need it solves that plain Tailwind + native elements can't
- Every component built this way already has 100% test coverage and passed multiple accessibility-focused review rounds (arrow-key navigation, focus trap, `aria-expanded`/`aria-controls`, `aria-labelledby`/`aria-describedby`), so the "Radix gives better baseline accessibility for free" argument from ADR-006 hasn't yet been worth its setup cost in practice

## Risks (Toy Problem Fallacy)

This decision generalizes from what's been built so far (static layout containers, one confirm modal, a 2-item command list) to an implicit belief that hand-building will keep scaling. That's a fallacy: easy cases being cheap with Tailwind + native HTML says nothing about harder cases, which need capabilities Radix specifically exists to solve and that a dozen lines of Tailwind do not replicate:

- **Positioning** — popper-style collision detection/flipping so popovers, dropdowns, and tooltips don't clip at viewport edges or inside scroll containers
- **Portal rendering** — escaping ancestor `overflow`/stacking contexts, which plain in-tree elements cannot do
- **Compound focus management** — roving tabindex for menus with submenus, listbox+input coordination for comboboxes; the Tab trap hand-written for `CommandPalette` works only because it's a flat list of 2 items, and does not generalize to a tree view or multi-level menu without real state-machine work
- **Consistent dismissal semantics** across nested/stacked layers

Concrete evidence this risk is already real, not hypothetical:
- A stacking-context (z-index) bug was found and fixed between `Header` and `Sidebar` — the *simplest possible* two-panel layout already produced this failure class. It was only catchable via a real browser viewport + `elementFromPoint`; jsdom/unit tests cannot detect positioning/stacking bugs at all, so most future floating elements won't get an equivalent verification pass by default.
- `ConfirmDialog` (native `<dialog>`, browser-native focus trap) and `CommandPalette` (custom `<div>`, hand-rolled Tab trap) already implement "modal-like" behavior two different ways. Without a shared primitive, each new component re-implements the same accessibility contract slightly differently, and this inconsistency compounds with every addition.

The planned Key Browser (next major feature per the roadmap) is exactly the surface where this would bite: virtualized lists for large keyspaces, likely a combobox for search, per-key context menus, and Monaco-based value editors that must coordinate focus with a surrounding dialog. That is a materially bigger lift than a linear extrapolation of what exists today.

## Consequences
- `docs/ARCHITECTURE.md`'s frontend module structure no longer lists a `components/ui/` (Shadcn/ui) folder — components live directly under `components/common/` and `components/layout/`
- No `components.json`, Radix UI, `class-variance-authority`, `clsx`, or `tailwind-merge` dependency exists in `rediboard-web/package.json`
- Each new interactive component must implement its own keyboard/focus/ARIA behavior (as `ConfirmDialog` and `CommandPalette` already do) instead of inheriting it from a Radix primitive — this is more manual work per component but keeps the dependency surface minimal
- **Hard trigger, not a vague "revisit later":** before starting the Key Browser feature, adopt Radix UI primitives (directly, or via Shadcn/ui) for **combobox, dropdown/context-menu, and popover** specifically — not a wholesale rewrite of existing components, just the primitives whose positioning/focus/portal behavior is genuinely hard to get right by hand. `ConfirmDialog`, `CommandPalette`, and the layout components built under this ADR are not required to be migrated; this trigger governs *new* complex-interaction components only.

## Amendment (2026-12-11)
In practice, Key Browser (`US-004`–`US-008`), CLI Console, Dashboard, and Saved Views were all completed using hand-built Tailwind components, native HTML elements (`<dialog>`, `<select>`, `<textarea>`), and built-in vertical row virtualization in `DataTable.tsx` (`VIRTUALIZATION_THRESHOLD = 100`) without adopting Radix UI, Shadcn/ui, or Monaco Editor. All components maintain 100% Vitest coverage and Playwright E2E verification. Revisit Radix UI only if future Phase 2 features require multi-level floating popovers or nested context menus.

## Amendment (2026-12-28)
The UI/UX overhaul triggered the explicit adoption clause defined under *Consequences* above. To eliminate positioning, portal-clipping, dismissal, and focus-management bugs in floating controls without introducing a full component library rewrite:
- Added `@radix-ui/react-popover` (MIT) for the searchable `InstanceSwitcher` and `DatabaseSwitcher` grid popover.
- Added `@radix-ui/react-dropdown-menu` (MIT) for the consolidated Key Browser `Export` menu.
- Added `lucide-react` (ISC) for consistent SVG iconography replacing raw Unicode/emoji glyphs.
All three packages are permissively licensed and compatible with RediBoard's MIT license. Existing layout components and native `<dialog>` modals remain hand-built with Tailwind CSS.
