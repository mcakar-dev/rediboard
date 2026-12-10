import { useState } from 'react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { CommandPalette } from './components/common/CommandPalette'
import { ErrorBoundary } from './components/common/ErrorBoundary'
import { ToastContainer } from './components/common/ToastContainer'
import { AppLayout } from './components/layout/AppLayout'
import { CliConsoleView } from './features/cli/CliConsoleView'
import { DashboardView } from './features/dashboard/DashboardView'
import { KeyBrowser } from './features/keys/KeyBrowser'
import { InstancesList } from './features/settings/InstancesList'
import { SavedViewsView } from './features/views/SavedViewsView'
import { useTheme } from './hooks/useTheme'

function App() {
  useTheme()
  const [queryClient] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: {
            retry: 1,
            refetchOnWindowFocus: false,
          },
        },
      }),
  )

  return (
    <ErrorBoundary fallbackTitle="Application error">
      <QueryClientProvider client={queryClient}>
        <BrowserRouter>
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
            </Route>
          </Routes>
          <CommandPalette />
          <ToastContainer />
        </BrowserRouter>
      </QueryClientProvider>
    </ErrorBoundary>
  )
}

export default App
