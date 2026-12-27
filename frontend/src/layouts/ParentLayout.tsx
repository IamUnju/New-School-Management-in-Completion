import { NavLink, Outlet } from 'react-router'
import { useTranslation } from 'react-i18next'
import { CalendarDays, GraduationCap, Home, Wallet } from 'lucide-react'
import { LanguageSwitcher } from '@/components/navigation/LanguageSwitcher'
import { UserMenu } from '@/components/navigation/UserMenu'
import { OfflineBanner } from '@/components/navigation/OfflineBanner'
import { cn } from '@/core/utils/cn'

const tabs = [
  { to: '/parent', key: 'home', icon: Home, end: true },
  { to: '/parent/results', key: 'results', icon: GraduationCap, end: false },
  { to: '/parent/fees', key: 'fees', icon: Wallet, end: false },
  { to: '/parent/events', key: 'events', icon: CalendarDays, end: false },
]

/** Mobile-first layout for parents: compact top bar and bottom tab navigation. */
export function ParentLayout() {
  const { t } = useTranslation()
  return (
    <div className="mx-auto flex min-h-svh max-w-2xl flex-col bg-background">
      <header className="dark chrome sticky top-0 z-30 flex h-14 items-center justify-between px-4">
        <p className="flex items-center gap-2 font-bold">
          <span className="flex size-8 items-center justify-center rounded-lg bg-primary text-primary-foreground">
            <GraduationCap className="size-5" />
          </span>
          {t('portals.parent.title')}
        </p>
        <div className="flex items-center gap-1">
          <LanguageSwitcher />
          <UserMenu />
        </div>
      </header>
      <OfflineBanner />
      <main className="relative flex-1 pb-24">
        <div className="dark chrome absolute inset-x-0 top-0 h-36 rounded-b-[2rem]" aria-hidden="true" />
        <div className="relative p-4">
          <Outlet />
        </div>
      </main>
      <nav className="fixed inset-x-0 bottom-0 z-30 border-t bg-card shadow-[0_-2px_8px_rgb(16_24_40/0.06)]" aria-label={t('nav.main')}>
        <div className="mx-auto grid max-w-2xl grid-cols-4">
          {tabs.map((tab) => (
            <NavLink
              key={tab.to}
              to={tab.to}
              end={tab.end}
              className={({ isActive }) =>
                cn('flex flex-col items-center gap-1 py-2 text-xs text-muted-foreground', isActive && 'font-semibold text-primary-strong')
              }
            >
              <tab.icon className="size-5" />
              {t(`portals.parent.tabs.${tab.key}`)}
            </NavLink>
          ))}
        </div>
      </nav>
    </div>
  )
}
