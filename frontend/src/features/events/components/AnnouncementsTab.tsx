import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { EyeOff, Pencil, Plus, Send, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Textarea } from '@/components/ui/textarea'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate, formatDateTime } from '@/core/utils/format'
import { useSchoolKey } from '@/features/school/hooks/useSchoolQueries'
import { Pager } from '@/features/finance/components/FinanceUi'
import { eventsApi, type AnnouncementInput } from '../api/eventsApi'
import type { Announcement, Audience } from '../types'
import { AudienceBadges, AudiencePicker } from './AudiencePicker'
import { useEventsMutation } from '../hooks/useEventsMutation'

const STATE_VARIANT: Record<Announcement['state'], 'secondary' | 'success' | 'outline'> = { DRAFT: 'secondary', ACTIVE: 'success', EXPIRED: 'outline' }

/** Notices for the school or part of it; publishing can also send them by SMS. */
export function AnnouncementsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const school = useSchoolKey()
  const manage = can(Permissions.EVENTS_MANAGE)
  const [page, setPage] = useState(0)
  const [editing, setEditing] = useState<Announcement | 'new' | null>(null)
  const list = useQuery({
    queryKey: ['events', school, 'announcements', page], queryFn: () => eventsApi.announcements(page, 20),
    enabled: school !== 'none', placeholderData: keepPreviousData,
  })
  const publish = useEventsMutation((id: string) => eventsApi.publishAnnouncement(id), 'events.announcements.published')
  const withdraw = useEventsMutation((id: string) => eventsApi.withdrawAnnouncement(id), 'events.announcements.withdrawn')
  const remove = useEventsMutation((id: string) => eventsApi.deleteAnnouncement(id), 'common.deleted')
  return (
    <section className="grid gap-3">
      {manage && <Button size="sm" className="justify-self-start" onClick={() => setEditing('new')}><Plus /> {t('events.announcements.new')}</Button>}
      {list.data?.content.length === 0 && <p className="rounded-2xl border bg-card p-6 text-center text-sm text-muted-foreground">{t('events.announcements.empty')}</p>}
      <div className="grid gap-3 lg:grid-cols-2">
        {list.data?.content.map((a) => (
          <article key={a.id} className="grid gap-2 rounded-2xl border bg-card p-4 shadow-[0_1px_3px_rgb(16_24_40/0.06)]">
            <div className="flex flex-wrap items-start justify-between gap-2">
              <h2 className="font-semibold">{a.title}</h2>
              <Badge variant={STATE_VARIANT[a.state]}>{t(`events.announcements.state.${a.state}`)}</Badge>
            </div>
            <p className="whitespace-pre-line text-sm">{a.content}</p>
            <AudienceBadges audiences={a.audiences} />
            <p className="text-xs text-muted-foreground">
              {a.createdByName}
              {a.publishedAt && ` · ${t('events.announcements.publishedAt', { at: formatDateTime(a.publishedAt) })}`}
              {a.expiresAt && ` · ${t('events.announcements.expires', { at: formatDate(a.expiresAt) })}`}
              {a.sendSms && ` · SMS`}
            </p>
            {manage && (
              <div className="flex flex-wrap gap-1">
                {a.state === 'DRAFT' && (
                  <>
                    <Button size="sm" disabled={publish.isPending} onClick={() => publish.mutate(a.id)}><Send /> {t('events.announcements.publish')}</Button>
                    <Button size="sm" variant="outline" onClick={() => setEditing(a)}><Pencil /> {t('common.edit')}</Button>
                    <Button size="sm" variant="ghost" disabled={remove.isPending} onClick={() => remove.mutate(a.id)}><Trash2 /> {t('common.delete')}</Button>
                  </>
                )}
                {a.state === 'ACTIVE' && (
                  <Button size="sm" variant="outline" disabled={withdraw.isPending} onClick={() => withdraw.mutate(a.id)}><EyeOff /> {t('events.announcements.withdraw')}</Button>
                )}
              </div>
            )}
          </article>
        ))}
      </div>
      {list.data && <Pager page={page} totalPages={list.data.totalPages} total={list.data.totalElements} onChange={setPage} />}
      {editing && <AnnouncementForm announcement={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} />}
    </section>
  )
}

function AnnouncementForm({ announcement, onClose }: { announcement?: Announcement; onClose: () => void }) {
  const { t } = useTranslation()
  const [title, setTitle] = useState(announcement?.title ?? '')
  const [content, setContent] = useState(announcement?.content ?? '')
  const [expiresAt, setExpiresAt] = useState(announcement?.expiresAt?.slice(0, 10) ?? '')
  const [sendSms, setSendSms] = useState(announcement?.sendSms ?? false)
  const [audiences, setAudiences] = useState<Audience[]>(announcement?.audiences ?? [{ type: 'ALL' }])
  const [publishNow, setPublishNow] = useState(false)
  const body = (): AnnouncementInput => ({
    title: title.trim(), content: content.trim(), sendSms, audiences, expiresAt: expiresAt ? `${expiresAt}T23:59:00+03:00` : undefined,
  })
  const save = useEventsMutation(() => (announcement
    ? eventsApi.updateAnnouncement(announcement.id, body())
    : eventsApi.createAnnouncement(body(), publishNow)), publishNow ? 'events.announcements.published' : 'common.saved')
  const valid = title.trim() && content.trim() && audiences.length > 0
  return (
    <FormDialog open wide onOpenChange={(o) => !o && onClose()} title={announcement ? t('common.edit') : t('events.announcements.new')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                submitLabel={publishNow ? t('events.announcements.publish') : t('common.save')}
                onSubmit={async (e) => { e.preventDefault(); if (!valid) return; await save.mutateAsync(undefined); onClose() }}>
      <FormField id="anTitle" label={t('events.title')}><Input id="anTitle" value={title} maxLength={200} onChange={(e) => setTitle(e.target.value)} required /></FormField>
      <FormField id="anContent" label={t('events.announcements.content')} hint={sendSms ? t('messages.length', { count: content.length }) : undefined}>
        <Textarea id="anContent" rows={5} maxLength={4000} value={content} onChange={(e) => setContent(e.target.value)} required />
      </FormField>
      <FormField id="anExp" label={t('events.announcements.expiresAt')}><Input id="anExp" type="date" value={expiresAt} onChange={(e) => setExpiresAt(e.target.value)} /></FormField>
      <FormField id="anAud" label={t('events.audience.label')}><AudiencePicker value={audiences} onChange={setAudiences} /></FormField>
      <label className="flex items-center gap-2 text-sm"><Checkbox checked={sendSms} onChange={(e) => setSendSms(e.target.checked)} /> {t('events.announcements.sendSms')}</label>
      {!announcement && <label className="flex items-center gap-2 text-sm"><Checkbox checked={publishNow} onChange={(e) => setPublishNow(e.target.checked)} /> {t('events.announcements.publishNow')}</label>}
    </FormDialog>
  )
}
