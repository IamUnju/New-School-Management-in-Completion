import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Pencil, RotateCcw, Send, Undo2, Users } from 'lucide-react'
import { Checkbox } from '@/components/ui/checkbox'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { Tabs } from '@/components/ui/tabs'
import { Textarea } from '@/components/ui/textarea'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { PageHeader } from '@/components/forms/PageHeader'
import { problemMessage } from '@/core/api/axiosClient'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDateTime } from '@/core/utils/format'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { useSchoolKey, useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'
import { Pager } from '@/features/finance/components/FinanceUi'
import { communicationsApi } from '../api/communicationsApi'
import type { BulkAudience, DeliveryStatus, MessageTemplate, Preference } from '../types'
import { AudiencePicker } from '@/features/events'
import type { Audience } from '@/features/events'

const TYPES = ['INVOICE_ISSUED', 'FEE_REMINDER', 'FEE_OVERDUE', 'PAYMENT_RECEIVED', 'EXAM_NUMBER_ISSUED', 'RESULTS_PUBLISHED',
  'STUDENT_ABSENT', 'EVENT_ANNOUNCED', 'EVENT_REMINDER', 'ANNOUNCEMENT', 'EXAM_SCHEDULE', 'PAYROLL_PAID', 'BULK']
type Tab = 'outbox' | 'bulk' | 'templates' | 'preferences'
const TABS: Tab[] = ['outbox', 'bulk', 'templates', 'preferences']
const VARIANT: Record<DeliveryStatus, 'secondary' | 'success' | 'destructive' | 'default'> = { QUEUED: 'secondary', SENT: 'success', DELIVERED: 'success', FAILED: 'destructive' }

function useCommsMutation<V, R>(fn: (v: V) => Promise<R>, key = 'common.saved') {
  return useSchoolMutation(fn, (school) => [['communications', school]], key)
}

export default function MessagesPage() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const [params, setParams] = useSearchParams()
  useDocumentTitle(t('nav.communications'))
  const requested = params.get('tab') as Tab | null
  const tab: Tab = requested && TABS.includes(requested) ? requested : 'outbox'
  return (
    <div className="grid gap-6">
      <PageHeader title={t('nav.communications')} description={t('messages.intro')} />
      <SchoolRequired>
        <Tabs items={TABS.map((v) => ({ value: v, label: t(`messages.tabs.${v}`) }))}
              value={tab} onChange={(value) => setParams({ tab: value }, { replace: true })} />
        {tab === 'outbox' && <Outbox />}
        {tab === 'bulk' && <BulkSms />}
        {tab === 'templates' && <Templates canEdit={can(Permissions.COMMUNICATIONS_TEMPLATE_MANAGE)} />}
        {tab === 'preferences' && <Preferences />}
      </SchoolRequired>
    </div>
  )
}

function Outbox() {
  const { t } = useTranslation()
  const school = useSchoolKey()
  const [type, setType] = useState('')
  const [status, setStatus] = useState<DeliveryStatus | ''>('')
  const [page, setPage] = useState(0)
  const messages = useQuery({
    queryKey: ['communications', school, 'messages', type, status, page],
    queryFn: () => communicationsApi.messages({ type: type || undefined, status: status || undefined, page, size: 20 }),
    enabled: school !== 'none', placeholderData: keepPreviousData, refetchInterval: 15_000,
  })
  const retry = useCommsMutation((id: string) => communicationsApi.retry(id), 'messages.requeued')
  return (
    <div className="grid gap-3">
      <div className="flex flex-wrap gap-2">
        <Select aria-label={t('messages.type')} className="w-56" value={type} onChange={(e) => { setType(e.target.value); setPage(0) }}>
          <option value="">{t('messages.allTypes')}</option>
          {TYPES.map((x) => <option key={x} value={x}>{t(`messages.types.${x}`)}</option>)}
        </Select>
        <Select aria-label={t('finance.status')} className="w-40" value={status} onChange={(e) => { setStatus(e.target.value as DeliveryStatus | ''); setPage(0) }}>
          <option value="">{t('finance.allStatuses')}</option>
          {(['QUEUED', 'SENT', 'FAILED'] as const).map((s) => <option key={s} value={s}>{t(`messages.status.${s}`)}</option>)}
        </Select>
      </div>
      <SimpleTable rows={messages.data?.content} loading={messages.isLoading} rowKey={(m) => m.id} empty={t('messages.empty')}
        columns={[
          { key: 'd', header: t('finance.date'), className: 'hidden md:table-cell whitespace-nowrap', cell: (m) => formatDateTime(m.createdAt) },
          { key: 'm', header: t('messages.message'), cell: (m) => <span><span className="text-xs text-muted-foreground">{t(`messages.types.${m.type}`, { defaultValue: m.type })}</span><span className="block">{m.message}</span></span> },
          { key: 'r', header: t('messages.recipient'), cell: (m) => (
            <ul className="grid gap-1">
              {m.recipients.map((r) => (
                <li key={r.id} className="flex flex-wrap items-center gap-1 text-xs">
                  <span>{r.name ?? r.phone}</span> <Badge variant={VARIANT[r.status]}>{t(`messages.status.${r.status}`)}</Badge>
                  {r.status === 'FAILED' && <Button size="sm" variant="ghost" onClick={() => retry.mutate(r.id)}><RotateCcw /> {t('messages.retry')}</Button>}
                  {r.lastError && <span className="block w-full text-destructive">{r.lastError}</span>}
                </li>
              ))}
            </ul>
          ) },
        ]} />
      {messages.data && <Pager page={page} totalPages={messages.data.totalPages} total={messages.data.totalElements} onChange={setPage} />}
    </div>
  )
}

function Templates({ canEdit }: { canEdit: boolean }) {
  const { t } = useTranslation()
  const school = useSchoolKey()
  const templates = useQuery({ queryKey: ['communications', school, 'templates'], queryFn: communicationsApi.templates, enabled: school !== 'none' })
  const [editing, setEditing] = useState<MessageTemplate | null>(null)
  const reset = useCommsMutation((id: string) => communicationsApi.resetTemplate(id), 'messages.templateReset')
  return (
    <div className="grid gap-3">
      <p className="text-sm text-muted-foreground">{t('messages.templatesHint')} {['school_name', 'student_name', 'amount', 'balance', 'control_number', 'examination_number'].map((p) => <code key={p} className="mr-1 rounded bg-muted px-1 text-xs">{`{{${p}}}`}</code>)}</p>
      <SimpleTable rows={templates.data} loading={templates.isLoading} rowKey={(x) => x.id} empty={t('messages.empty')}
        columns={[
          { key: 'n', header: t('messages.type'), cell: (x) => <span className="font-medium">{t(`messages.types.${x.name}`, { defaultValue: x.name })}<span className="block text-xs font-normal text-muted-foreground">{x.channel} · {x.languageCode === 'sw' ? 'Kiswahili' : 'English'}{x.custom ? ` · ${t('messages.custom')}` : ''}</span></span> },
          { key: 'b', header: t('messages.message'), cell: (x) => <span className="text-sm">{x.body}</span> },
          { key: 'a', header: '', className: 'w-24 text-right', cell: (x) => canEdit && (
            <div className="flex justify-end">
              <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setEditing(x)}><Pencil /></Button>
              {x.custom && <Button size="icon" variant="ghost" aria-label={t('messages.resetTemplate')} onClick={() => reset.mutate(x.id)}><Undo2 /></Button>}
            </div>
          ) },
        ]} />
      {editing && <TemplateDialog template={editing} onClose={() => setEditing(null)} />}
    </div>
  )
}

function TemplateDialog({ template, onClose }: { template: MessageTemplate; onClose: () => void }) {
  const { t } = useTranslation()
  const [body, setBody] = useState(template.body)
  const save = useCommsMutation(() => communicationsApi.saveTemplate({ name: template.name, channel: template.channel, languageCode: template.languageCode, subject: template.subject, body: body.trim() }))
  return (
    <FormDialog open wide onOpenChange={(o) => !o && onClose()} title={t('messages.editTemplate')} description={t('messages.placeholdersHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!body.trim()) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="tpBody" label={t('messages.message')} hint={t('messages.length', { count: body.length })}>
        <Textarea id="tpBody" rows={5} maxLength={1000} value={body} onChange={(e) => setBody(e.target.value)} />
      </FormField>
    </FormDialog>
  )
}

/** One SMS to a whole audience (parents, staff, a class …); recipients who opted out of bulk messages are skipped. */
function BulkSms() {
  const { t } = useTranslation()
  const [audiences, setAudiences] = useState<Audience[]>([{ type: 'PARENTS' }])
  const [message, setMessage] = useState('')
  const bulk = (): BulkAudience[] => audiences.map(({ type, classId, gradeLevelId }) => ({ type, classId, gradeLevelId }))
  const preview = useQuery({
    queryKey: ['communications', 'bulk-preview', JSON.stringify(audiences)],
    queryFn: () => communicationsApi.previewAudience(bulk()),
    enabled: audiences.length > 0,
  })
  const send = useCommsMutation(() => communicationsApi.sendBulk({ audiences: bulk(), message: message.trim() }), 'messages.bulk.queued')
  const parts = Math.max(1, Math.ceil(message.length / 160))
  return (
    <section className="grid max-w-3xl gap-4 rounded-2xl border bg-card p-4 sm:p-5">
      <FormField id="bkAud" label={t('events.audience.label')}><AudiencePicker value={audiences} onChange={setAudiences} /></FormField>
      <p className="flex items-center gap-2 text-sm text-muted-foreground">
        <Users className="size-4" />
        {preview.isError ? problemMessage(preview.error, t('common.failed'))
          : preview.data ? t('messages.bulk.recipients', { count: preview.data.recipients }) : t('common.pleaseWait')}
        {preview.data && preview.data.sample.length > 0 && <span className="truncate">({preview.data.sample.join(', ')}…)</span>}
      </p>
      <FormField id="bkMsg" label={t('messages.message')} hint={t('messages.bulk.length', { count: message.length, parts })}>
        <Textarea id="bkMsg" rows={5} maxLength={640} value={message} onChange={(e) => setMessage(e.target.value)} />
      </FormField>
      <Button className="justify-self-start" disabled={!message.trim() || audiences.length === 0 || !preview.data?.recipients || send.isPending}
              onClick={async () => { await send.mutateAsync(undefined); setMessage('') }}>
        <Send /> {t('messages.bulk.send', { count: preview.data?.recipients ?? 0 })}
      </Button>
    </section>
  )
}

/** Which automatic messages the signed-in user wants to receive. */
function Preferences() {
  const { t } = useTranslation()
  const prefs = useQuery({ queryKey: ['communications', 'preferences'], queryFn: communicationsApi.preferences })
  const [draft, setDraft] = useState<Preference[] | null>(null)
  const rows = draft ?? prefs.data ?? []
  const save = useSchoolMutation((list: Preference[]) => communicationsApi.updatePreferences(list), () => [['communications', 'preferences']])
  return (
    <section className="grid max-w-xl gap-3 rounded-2xl border bg-card p-4 sm:p-5">
      <p className="text-sm text-muted-foreground">{t('messages.preferences.hint')}</p>
      <ul className="grid gap-2">
        {rows.map((p) => (
          <li key={p.type}>
            <label className="flex items-center gap-2 text-sm">
              <Checkbox checked={p.enabled} onChange={(e) => setDraft(rows.map((x) => (x.type === p.type ? { ...x, enabled: e.target.checked } : x)))} />
              {t(`messages.types.${p.type}`, { defaultValue: p.type })}
            </label>
          </li>
        ))}
      </ul>
      <Button className="justify-self-start" disabled={!draft || save.isPending} onClick={async () => { await save.mutateAsync(rows); setDraft(null) }}>
        {t('common.save')}
      </Button>
    </section>
  )
}
