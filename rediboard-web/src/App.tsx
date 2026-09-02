import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { InstancesList } from './features/settings/InstancesList'

const queryClient = new QueryClient()

function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <div className="flex min-h-svh flex-col items-center justify-center gap-4">
        <h1 className="text-2xl font-semibold">RediBoard</h1>
        <InstancesList />
      </div>
    </QueryClientProvider>
  )
}

export default App
