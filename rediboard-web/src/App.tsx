import { Suspense, lazy, useState } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { CommandPalette } from './components/common/CommandPalette'
import { ErrorBoundary } from './components/common/ErrorBoundary'
import { ToastContainer } from './components/common/ToastContainer'
import { AppLayout } from './components/layout/AppLayout'
import { useTheme } from './hooks/useTheme'
import { shouldRetryQuery } from './lib/errors'

const InstancesList = lazy(() =>
  import('./features/settings/InstancesList').then((m) => ({ default: m.InstancesList })),
)
const KeyBrowser = lazy(() =>
  import('./features/keys/KeyBrowser').then((m) => ({ default: m.KeyBrowser })),
)
const CliConsoleView = lazy(() =>
  import('./features/cli/CliConsoleView').then((m) => ({ default: m.CliConsoleView })),
)
const DashboardView = lazy(() =>
  import('./features/dashboard/DashboardView').then((m) => ({ default: m.DashboardView })),
)
const SavedViewsView = lazy(() =>
  import('./features/views/SavedViewsView').then((m) => ({ default: m.SavedViewsView })),
)

function RouteFallback() {
  return <p className="p-4 text-sm text-neutral-500">Loading view…</p>
}

export function AppRoutes() {
  return (
    <Suspense fallback={<RouteFallback />}>
      <Routes>
        <Route element={<AppLayout />}>
          <Route index element={<Navigate to="/instances" replace />} />
          <Route path="instances" element={<InstancesList />} />
          <Route path="keys" element={<KeyBrowser />} />
          <Route path="instances/:instanceId/databases/:db/keys" element={<KeyBrowser />} />
          <Route path="cli" element={<CliConsoleView />} />
          <Route path="instances/:instanceId/databases/:db/cli" element={<CliConsoleView />} />
          <Route path="dashboard" element={<DashboardView />} />
          <Route path="instances/:instanceId/dashboard" element={<DashboardView />} />
          <Route path="views" element={<SavedViewsView />} />
          <Route path="*" element={<Navigate to="/instances" replace />} />
        </Route>
      </Routes>
    </Suspense>
  )
}

function App() {
  useTheme()
  const [queryClient] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: {
            retry: shouldRetryQuery,
            refetchOnWindowFocus: false,
          },
        },
      }),
  )

  return (
    <ErrorBoundary fallbackTitle="Application error">
      <QueryClientProvider client={queryClient}>
        <BrowserRouter>
          <AppRoutes />
          <CommandPalette />
          <ToastContainer />
        </BrowserRouter>
      </QueryClientProvider>
    </ErrorBoundary>
  )
}

export default App
