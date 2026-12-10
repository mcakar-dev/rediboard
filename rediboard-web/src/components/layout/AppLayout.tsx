import { Outlet, useLocation } from 'react-router-dom'
import { ErrorBoundary } from '@/components/common/ErrorBoundary'
import { Breadcrumb } from './Breadcrumb'
import { Header } from './Header'
import { Sidebar } from './Sidebar'
import { StatusBar } from './StatusBar'

export function AppLayout() {
  const location = useLocation()

  return (
    <div className="flex h-svh flex-col overflow-hidden">
      <Header />
      <div className="flex min-h-0 flex-1 overflow-hidden">
        <Sidebar />
        <main className="flex min-h-0 min-w-0 flex-1 flex-col overflow-hidden">
          <Breadcrumb />
          <div className="flex min-h-0 flex-1 flex-col overflow-hidden px-4 pb-4">
            <ErrorBoundary key={location.pathname} fallbackTitle="View failed to render">
              <Outlet />
            </ErrorBoundary>
          </div>
        </main>
      </div>
      <StatusBar />
    </div>
  )
}
