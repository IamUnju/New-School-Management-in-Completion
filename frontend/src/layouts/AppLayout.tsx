import { Outlet } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Menu } from 'lucide-react'
import { Sidebar } from '@/components/navigation/Sidebar'
import { LanguageSwitcher } from '@/components/navigation/LanguageSwitcher'
import { ThemeToggle } from '@/components/navigation/ThemeToggle'
import { UserMenu } from '@/components/navigation/UserMenu'
import { SchoolSwitcher } from '@/components/navigation/SchoolSwitcher'
import { ApprovalsBell } from '@/components/navigation/ApprovalsBell'
import { OfflineBanner } from '@/components/navigation/OfflineBanner'
import { useAuthStore } from '@/core/auth/authStore'
import { Button } from '@/components/ui/button'
import { useUiStore } from '@/core/hooks/useUiStore'

/**
 * Staff layout: navy sidebar built from permissions (drawer on phones), navy top bar, and a navy hero band behind the
 * page header that the first row of cards overlaps.
 */
export function AppLayout() {
  const { t } = useTranslation()
  const { sidebarOpen, setSidebarOpen } = useUiStore()
  const superAdministrator = useAuthStore((state) => state.user?.superAdministrator)

  return (
    <div className="flex min-h-svh bg-background">
      <aside className="hidden w-64 shrink-0 lg:block">
        <div className="sticky top-0 h-svh">
          <Sidebar />
        </div>
      </aside>

      {sidebarOpen && (
        <div className="fixed inset-0 z-40 lg:hidden" role="dialog" aria-modal="true">
          <div className="absolute inset-0 bg-black/50" onClick={() => setSidebarOpen(false)} />
          <div className="absolute inset-y-0 left-0 w-72 shadow-xl">
            <Sidebar onNavigate={() => setSidebarOpen(false)} />
          </div>
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="dark chrome sticky top-0 z-30 flex h-16 items-center gap-1 border-b border-white/5 px-3 sm:gap-2 sm:px-4">
          <Button variant="ghost" size="icon" className="lg:hidden" onClick={() => setSidebarOpen(true)} aria-label={t('nav.open')}>
            <Menu />
          </Button>
          <div className="flex-1" />
          {superAdministrator && <SchoolSwitcher />}
          <ApprovalsBell />
          <LanguageSwitcher />
          <ThemeToggle />
          <UserMenu />
        </header>
        <OfflineBanner />
        <main className="relative min-w-0 flex-1">
          <div className="dark chrome absolute inset-x-0 top-0 h-44 rounded-b-[2rem] sm:h-40" aria-hidden="true" />
          <div className="relative p-4 md:p-6">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  )
}
