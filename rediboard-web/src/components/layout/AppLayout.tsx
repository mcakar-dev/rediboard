import { Outlet } from 'react-router-dom'
import { Breadcrumb } from './Breadcrumb'
import { Header } from './Header'
import { Sidebar } from './Sidebar'
import { StatusBar } from './StatusBar'

export function AppLayout() {
  return (
    <div className="flex h-svh flex-col overflow-hidden">
      <Header />
      <div className="flex min-h-0 flex-1 overflow-hidden">
        <Sidebar />
        <main className="flex min-h-0 min-w-0 flex-1 flex-col overflow-hidden">
          <Breadcrumb />
          <div className="flex min-h-0 flex-1 flex-col overflow-hidden px-4 pb-4">
            <Outlet />
          </div>
        </main>
      </div>
      <StatusBar />
    </div>
  )
}
