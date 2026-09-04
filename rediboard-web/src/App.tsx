import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { CommandPalette } from './components/common/CommandPalette'
import { ToastContainer } from './components/common/ToastContainer'
import { AppLayout } from './components/layout/AppLayout'
import { InstancesList } from './features/settings/InstancesList'
import { useTheme } from './hooks/useTheme'

const queryClient = new QueryClient()

function App() {
  useTheme()

  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Routes>
          <Route element={<AppLayout />}>
            <Route index element={<Navigate to="/instances" replace />} />
            <Route path="instances" element={<InstancesList />} />
          </Route>
        </Routes>
        <CommandPalette />
        <ToastContainer />
      </BrowserRouter>
    </QueryClientProvider>
  )
}

export default App
