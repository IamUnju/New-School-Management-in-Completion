import { NavLink } from 'react-router'
import { useTranslation } from 'react-i18next'
import { GraduationCap } from 'lucide-react'
import { cn } from '@/core/utils/cn'
import { hasAnyPermission } from '@/core/permissions/usePermissions'
import { useAuthStore } from '@/core/auth/authStore'
import { navSections } from './navItems'

interface SidebarProps {
  onNavigate?: () => void
}

/** Navy navigation rail; the active item is green. Items come from the user's permissions. */
export function Sidebar({ onNavigate }: SidebarProps) {
  const { t } = useTranslation()
  const user = useAuthStore((state) => state.user)

  const sections = navSections
    .map((section) => ({ ...section, items: section.items.filter((item) => hasAnyPermission(user, item.anyOf)) }))
    .filter((section) => section.items.length > 0)

  return (
    <nav className="dark chrome flex h-full flex-col gap-5 overflow-y-auto border-r border-white/5 p-3" aria-label={t('nav.main')}>
      <div className="flex items-center gap-3 px-2 py-3">
        <span className="flex size-10 items-center justify-center rounded-xl bg-primary text-primary-foreground shadow-lg shadow-primary/20">
          <GraduationCap className="size-6" />
        </span>
        <div className="min-w-0 leading-tight">
          <p className="text-base font-bold tracking-tight">{t('app.shortName')}</p>
          <p className="max-w-40 truncate text-xs text-muted-foreground">{user?.schoolName ?? t('app.allSchools')}</p>
        </div>
      </div>
      {sections.map((section) => (
        <div key={section.key} className="grid gap-0.5">
          <p className="px-3 pb-1 text-[11px] font-semibold uppercase tracking-wider text-muted-foreground/80">
            {t(`nav.sections.${section.key}`)}
          </p>
          {section.items.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.to === '/'}
              onClick={onNavigate}
              className={({ isActive }) =>
                cn(
                  'relative flex items-center gap-3 rounded-lg px-3 py-2 text-sm text-foreground/80 transition-colors hover:bg-white/5 hover:text-foreground',
                  isActive && 'bg-primary/15 font-medium text-primary hover:bg-primary/20 hover:text-primary',
                )
              }
            >
              {({ isActive }) => (
                <>
                  {isActive && <span className="absolute inset-y-1.5 left-0 w-1 rounded-r bg-primary" aria-hidden="true" />}
                  <item.icon className="size-4" />
                  {t(`nav.${item.key}`)}
                </>
              )}
            </NavLink>
          ))}
        </div>
      ))}
    </nav>
  )
}
