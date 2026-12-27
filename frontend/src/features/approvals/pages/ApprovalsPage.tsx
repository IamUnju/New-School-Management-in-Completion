import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Check, Pencil, X } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { Skeleton } from '@/components/ui/skeleton'
import { Tabs } from '@/components/ui/tabs'
import { Textarea } from '@/components/ui/textarea'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { PageHeader } from '@/components/forms/PageHeader'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDateTime, formatMoney } from '@/core/utils/format'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { Pager } from '@/features/finance/components/FinanceUi'
import { approvalsApi } from '../api/approvalsApi'
import { useApprovalInbox, useApprovalMutation } from '../hooks/useApprovals'
import type { ApprovalRequest, Workflow } from '../types'

type Tab = 'inbox' | 'history' | 'workflows'
type Status = ApprovalRequest['status']

const VARIANT: Record<Status, 'secondary' | 'success' | 'destructive' | 'outline'> = {
  PENDING: 'secondary', APPROVED: 'success', REJECTED: 'destructive', CANCELLED: 'outline',
}

function StatusBadge({ status }: { status: Status }) {
  const { t } = useTranslation()
  return <Badge variant={VARIANT[status]}>{t(`approvals.status.${status}`)}</Badge>
}

/** One place to decide every request that needs a second person: results, reversals, payroll and expenses. */
export default function ApprovalsPage() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  useDocumentTitle(t('nav.approvals'))
  const [params, setParams] = useSearchParams()
  const oversee = can(Permissions.APPROVAL_WORKFLOW_MANAGE, Permissions.AUDIT_VIEW)
  const tabs: Tab[] = oversee ? ['inbox', 'history', 'workflows'] : ['inbox']
  const requested = params.get('tab') as Tab | null
  const tab: Tab = requested && tabs.includes(requested) ? requested : 'inbox'
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.approvals')} description={t('approvals.intro')} />
      <SchoolRequired>
        {tabs.length > 1 && (
          <Tabs items={tabs.map((v) => ({ value: v, label: t(`approvals.tabs.${v}`) }))} value={tab}
                onChange={(value) => setParams({ tab: value }, { replace: true })} />
        )}
        {tab === 'inbox' && <Inbox />}
        {tab === 'history' && <History />}
        {tab === 'workflows' && <Workflows canEdit={can(Permissions.APPROVAL_WORKFLOW_MANAGE)} />}
      </SchoolRequired>
    </div>
  )
}

function Inbox() {
  const { t } = useTranslation()
  const inbox = useApprovalInbox()
  const [deciding, setDeciding] = useState<{ request: ApprovalRequest; approve: boolean } | null>(null)
  if (inbox.isLoading) return <Skeleton className="h-40" />
  if (inbox.isError) return <p className="text-sm text-destructive">{problemMessage(inbox.error, t('common.failed'))}</p>
  const rows = inbox.data ?? []
  if (rows.length === 0) {
    return <p className="rounded-2xl border bg-card p-6 text-center text-sm text-muted-foreground">{t('approvals.inboxEmpty')}</p>
  }
  return (
    <div className="grid gap-3 md:grid-cols-2">
      {rows.map((r) => (
        <article key={r.id} className="grid gap-3 rounded-2xl border bg-card p-4 shadow-[0_1px_3px_rgb(16_24_40/0.06)]">
          <div className="flex flex-wrap items-start justify-between gap-2">
            <div className="min-w-0">
              <p className="text-xs font-medium uppercase tracking-wide text-muted-foreground">{t(`approvals.workflows.${r.workflowName}`, { defaultValue: r.workflowName })}</p>
              <h2 className="font-semibold">{r.summary ?? r.entityType}</h2>
            </div>
            {r.amount !== undefined && r.amount !== null && <span className="text-lg font-bold tabular-nums">{formatMoney(r.amount)}</span>}
          </div>
          <p className="text-sm text-muted-foreground">
            {t('approvals.requestedBy', { name: r.requestedBy ?? '—', at: formatDateTime(r.createdAt) })}
            {' · '}{t('approvals.stepOf', { step: r.currentStep, steps: r.steps })}
            {r.waitingFor && <> · {t('approvals.waitingFor', { role: r.waitingFor })}</>}
          </p>
          <ActionTrail request={r} />
          {r.canDecide ? (
            <div className="flex flex-wrap gap-2">
              <Button size="sm" onClick={() => setDeciding({ request: r, approve: true })}><Check /> {t('approvals.approve')}</Button>
              <Button size="sm" variant="outline" onClick={() => setDeciding({ request: r, approve: false })}><X /> {t('approvals.reject')}</Button>
            </div>
          ) : (
            <p className="text-xs text-muted-foreground">{t('approvals.cannotDecide')}</p>
          )}
        </article>
      ))}
      {deciding && <DecisionDialog request={deciding.request} approve={deciding.approve} onClose={() => setDeciding(null)} />}
    </div>
  )
}

function ActionTrail({ request }: { request: ApprovalRequest }) {
  const { t } = useTranslation()
  if (request.actions.length === 0) return null
  return (
    <ol className="grid gap-1 border-l-2 pl-3 text-xs">
      {request.actions.map((a, i) => (
        <li key={i}>
          <span className="font-medium">{a.userName ?? '—'}</span> · {t(`approvals.actions.${a.action}`, { defaultValue: a.action })} · {formatDateTime(a.at)}
          {a.comment && <span className="block text-muted-foreground">“{a.comment}”</span>}
        </li>
      ))}
    </ol>
  )
}

function DecisionDialog({ request, approve, onClose }: { request: ApprovalRequest; approve: boolean; onClose: () => void }) {
  const { t } = useTranslation()
  const [comment, setComment] = useState('')
  const decide = useApprovalMutation(() => (approve
    ? approvalsApi.approve(request.id, comment.trim() || undefined)
    : approvalsApi.reject(request.id, comment.trim())), approve ? 'approvals.approved' : 'approvals.rejected')
  const needsComment = !approve && comment.trim().length < 3
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={approve ? t('approvals.approve') : t('approvals.reject')}
                description={request.summary} pending={decide.isPending}
                error={decide.isError ? problemMessage(decide.error, t('common.failed')) : null}
                submitLabel={approve ? t('approvals.approve') : t('approvals.reject')}
                onSubmit={async (e) => { e.preventDefault(); if (needsComment) return; await decide.mutateAsync(undefined); onClose() }}>
      <FormField id="apComment" label={approve ? t('approvals.commentOptional') : t('approvals.reason')}
                 error={!approve && comment.length > 0 && needsComment ? t('approvals.reasonRequired') : undefined}>
        <Textarea id="apComment" rows={3} maxLength={500} value={comment} onChange={(e) => setComment(e.target.value)} required={!approve} />
      </FormField>
    </FormDialog>
  )
}

function History() {
  const { t } = useTranslation()
  const school = useSchoolKey()
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)
  const history = useQuery({
    queryKey: ['approvals', school, 'history', status, page],
    queryFn: () => approvalsApi.history({ status: status || undefined, page, size: 20 }),
    enabled: school !== 'none', placeholderData: keepPreviousData,
  })
  return (
    <div className="grid gap-3">
      <Select aria-label={t('approvals.statusLabel')} className="w-48" value={status} onChange={(e) => { setStatus(e.target.value); setPage(0) }}>
        <option value="">{t('approvals.allStatuses')}</option>
        {(['PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'] as const).map((s) => <option key={s} value={s}>{t(`approvals.status.${s}`)}</option>)}
      </Select>
      <SimpleTable rows={history.data?.content} loading={history.isLoading} rowKey={(r) => r.id} empty={t('approvals.historyEmpty')} columns={[
        { key: 'when', header: t('approvals.requested'), className: 'whitespace-nowrap', cell: (r) => formatDateTime(r.createdAt) },
        { key: 'what', header: t('approvals.request'), cell: (r) => (
          <span>
            <span className="block text-xs text-muted-foreground">{t(`approvals.workflows.${r.workflowName}`, { defaultValue: r.workflowName })}</span>
            <span className="font-medium">{r.summary}</span>
          </span>
        ) },
        { key: 'by', header: t('approvals.by'), className: 'hidden md:table-cell', cell: (r) => r.requestedBy },
        { key: 'decided', header: t('approvals.decidedBy'), className: 'hidden md:table-cell', cell: (r) => r.decidedBy ? `${r.decidedBy} · ${formatDateTime(r.decidedAt)}` : '' },
        { key: 'status', header: t('approvals.statusLabel'), cell: (r) => <StatusBadge status={r.status} /> },
      ]} />
      {history.data && <Pager page={page} totalPages={history.data.totalPages} total={history.data.totalElements} onChange={setPage} />}
    </div>
  )
}

function Workflows({ canEdit }: { canEdit: boolean }) {
  const { t } = useTranslation()
  const school = useSchoolKey()
  const workflows = useQuery({ queryKey: ['approvals', school, 'workflows'], queryFn: approvalsApi.workflows, enabled: school !== 'none' })
  const [editing, setEditing] = useState<Workflow | null>(null)
  return (
    <div className="grid gap-3">
      <p className="text-sm text-muted-foreground">{t('approvals.workflowsHint')}</p>
      <SimpleTable rows={workflows.data} loading={workflows.isLoading} rowKey={(w) => w.id} empty={t('approvals.historyEmpty')} columns={[
        { key: 'name', header: t('approvals.workflow'), cell: (w) => (
          <span>
            <span className="font-medium">{t(`approvals.workflows.${w.name}`, { defaultValue: w.name })}</span>
            {w.description && <span className="block text-xs text-muted-foreground">{w.description}</span>}
          </span>
        ) },
        { key: 'steps', header: t('approvals.steps'), cell: (w) => (
          <ol className="flex flex-wrap gap-1">
            {w.steps.map((s) => <li key={s.stepNumber}><Badge variant="outline">{s.stepNumber}. {s.roleName}</Badge></li>)}
          </ol>
        ) },
        { key: 'flags', header: '', className: 'hidden md:table-cell', cell: (w) => (
          <span className="flex flex-wrap gap-1">
            {!w.active && <Badge variant="outline">{t('approvals.inactive')}</Badge>}
            {w.allowSelfApproval && <Badge variant="secondary">{t('approvals.selfApproval')}</Badge>}
          </span>
        ) },
        { key: 'edit', header: '', className: 'w-12 text-right', cell: (w) => canEdit && (
          <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setEditing(w)}><Pencil /></Button>
        ) },
      ]} />
      {editing && <WorkflowDialog workflow={editing} onClose={() => setEditing(null)} />}
    </div>
  )
}

function WorkflowDialog({ workflow, onClose }: { workflow: Workflow; onClose: () => void }) {
  const { t } = useTranslation()
  const roles = useQuery({ queryKey: ['approvals', 'roles'], queryFn: approvalsApi.roles })
  const [roleIds, setRoleIds] = useState<string[]>(workflow.steps.map((s) => s.roleId))
  const [allowSelfApproval, setAllowSelfApproval] = useState(workflow.allowSelfApproval)
  const [active, setActive] = useState(workflow.active)
  const save = useApprovalMutation(() => approvalsApi.updateWorkflow(workflow.id, { roleIds: roleIds.filter(Boolean), allowSelfApproval, active }))
  const set = (i: number, id: string) => setRoleIds((all) => all.map((r, j) => (j === i ? id : r)))
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t(`approvals.workflows.${workflow.name}`, { defaultValue: workflow.name })}
                description={t('approvals.editHint')} pending={save.isPending}
                error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-2">
        {roleIds.map((id, i) => (
          <div key={i} className="flex items-center gap-2">
            <span className="w-16 shrink-0 text-sm text-muted-foreground">{t('approvals.step', { n: i + 1 })}</span>
            <Select aria-label={t('approvals.step', { n: i + 1 })} value={id} onChange={(e) => set(i, e.target.value)}>
              <option value="">{t('common.choose')}</option>
              {roles.data?.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}
            </Select>
            <Button type="button" size="icon" variant="ghost" aria-label={t('common.remove')} disabled={roleIds.length <= 1}
                    onClick={() => setRoleIds((all) => all.filter((_, j) => j !== i))}><X /></Button>
          </div>
        ))}
        {roleIds.length < 5 && (
          <Button type="button" variant="outline" size="sm" className="justify-self-start" onClick={() => setRoleIds((all) => [...all, ''])}>
            {t('approvals.addStep')}
          </Button>
        )}
      </div>
      <label className="flex items-center gap-2 text-sm"><Checkbox checked={allowSelfApproval} onChange={(e) => setAllowSelfApproval(e.target.checked)} /> {t('approvals.allowSelf')}</label>
      <label className="flex items-center gap-2 text-sm"><Checkbox checked={active} onChange={(e) => setActive(e.target.checked)} /> {t('approvals.active')}</label>
    </FormDialog>
  )
}
