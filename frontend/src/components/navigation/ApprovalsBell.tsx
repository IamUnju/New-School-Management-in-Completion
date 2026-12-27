import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Bell } from 'lucide-react'
import { useApprovalInbox } from '@/features/approvals/hooks/useApprovals'

/** Top-bar bell: how many approval requests wait for the signed-in user. Opens the approvals inbox. */
export function ApprovalsBell() {
  const { t } = useTranslation()
  const inbox = useApprovalInbox()
  const count = inbox.data?.filter((r) => r.canDecide).length ?? 0
  const label = count > 0 ? t('approvals.bellWaiting', { count }) : t('approvals.bellNone')
  return (
    <Link to="/admin/approvals" aria-label={label} title={label}
          className="relative inline-flex size-9 items-center justify-center rounded-md text-white/85 transition-colors hover:bg-white/10 hover:text-white">
      <Bell className="size-5" />
      {count > 0 && (
        <span className="absolute -right-0.5 -top-0.5 flex min-w-5 items-center justify-center rounded-full bg-destructive px-1 text-[11px] font-semibold leading-5 text-white">
          {count > 99 ? '99+' : count}
        </span>
      )}
    </Link>
  )
}
