import { useQuery } from '@tanstack/react-query'
import { systemApi } from '../api/systemApi'

export const systemKeys = {
  ping: ['system', 'ping'] as const,
}

export function useSystemPing() {
  return useQuery({ queryKey: systemKeys.ping, queryFn: systemApi.ping, staleTime: 30_000, retry: 1 })
}
