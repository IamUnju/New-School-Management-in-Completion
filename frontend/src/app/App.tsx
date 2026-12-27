import { AppProviders } from './providers/AppProviders'
import { AppRouter } from './router/AppRouter'
import { Toaster } from '@/components/ui/toaster'

export default function App() {
  return (
    <AppProviders>
      <AppRouter />
      <Toaster />
    </AppProviders>
  )
}
