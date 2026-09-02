import { useInstances } from '@/hooks/useInstances'

export function InstancesList() {
  const { data, isLoading, isError } = useInstances()

  if (isLoading) {
    return <p>Loading instances…</p>
  }

  if (isError) {
    return <p role="alert">Failed to load instances.</p>
  }

  return (
    <ul>
      {data?.map((instance) => (
        <li key={instance.id} className="flex gap-2">
          <span>{instance.name}</span>
          <span>{instance.status}</span>
        </li>
      ))}
    </ul>
  )
}
