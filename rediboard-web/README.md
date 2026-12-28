# rediboard-web

React + TypeScript + Vite frontend for [RediBoard](../README.md).

See the root [Development Guide](../docs/DEVELOPMENT.md) for full setup instructions. Quick reference for this package:

```bash
npm install
npm run dev            # start dev server (proxies /api to localhost:8080)
npm test                # run unit tests once
npm run test:watch      # run unit tests in watch mode
npm run test:coverage   # run unit tests with coverage (100% required — see vite.config.ts)
npm run lint            # eslint
npm run build           # tsc -b && vite build
```

## Stack

React 19, TypeScript (strict), Vite, Tailwind CSS v4 (hand-built components with targeted `@radix-ui/react-popover`, `@radix-ui/react-dropdown-menu`, and `lucide-react` — see [ADR-012](../docs/adr/012-hand-built-tailwind-components.md)), TanStack Query, TanStack Table v9, Zustand, React Router, Vitest + React Testing Library.

## Structure

See [Architecture — Frontend](../docs/ARCHITECTURE.md) for the full module layout (`components/`, `features/`, `hooks/`, `stores/`, `lib/`, `api/`).

