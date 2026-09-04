import { Outlet } from 'react-router-dom'
import { Breadcrumb } from './Breadcrumb'
import { Header } from './Header'
import { Sidebar } from './Sidebar'
import { StatusBar } from './StatusBar'

export function AppLayout() {
  return (
    <div className="flex min-h-svh flex-col">
      <Header />
      <div className="flex flex-1">
        <Sidebar />
        <main className="min-w-0 flex-1">
          <Breadcrumb />
          <div className="px-4 pb-4">
            <Outlet />
          </div>
        </main>
      </div>
      <StatusBar />
    </div>
  )
}
