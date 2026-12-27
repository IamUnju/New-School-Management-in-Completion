import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { Pencil, Plus, Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { ConfirmDialog } from '@/components/dialogs/ConfirmDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { schoolApi } from '../api/schoolApi'
import { schoolKeys, useSchoolMutation, useStreams } from '../hooks/useSchoolQueries'
import { streamSchema, type StreamValues } from '../validation/schoolSchemas'
import type { Stream } from '../types'

export function StreamsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const editable = can(Permissions.ACADEMIC_STRUCTURE_MANAGE)
  const streams = useStreams()
  const remove = useSchoolMutation(schoolApi.deleteStream, (s) => [schoolKeys.streams(s)], 'common.deleted')
  const [editing, setEditing] = useState<Stream | 'new' | null>(null)
  const [deleting, setDeleting] = useState<Stream | null>(null)

  return (
    <div className="grid gap-4">
      {editable && (
        <div>
          <Button onClick={() => setEditing('new')}><Plus /> {t('school.streams.add')}</Button>
        </div>
      )}
      <SimpleTable
        rows={streams.data}
        loading={streams.isLoading}
        rowKey={(row) => row.id}
        empty={t('common.noResults')}
        columns={[
          { key: 'name', header: t('school.streams.name'), cell: (row) => row.name },
          { key: 'code', header: t('school.streams.code'), cell: (row) => <span className="font-mono">{row.code}</span> },
          {
            key: 'actions', header: '', className: 'w-24 text-right',
            cell: (row) => editable && (
              <div className="flex justify-end gap-1">
                <Button size="icon" variant="ghost" aria-label={t('common.edit')} onClick={() => setEditing(row)}><Pencil /></Button>
                <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => setDeleting(row)}><Trash2 /></Button>
              </div>
            ),
          },
        ]}
      />
      {editing && <StreamDialog stream={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} />}
      <ConfirmDialog
        open={Boolean(deleting)}
        destructive
        title={t('school.streams.deleteTitle', { name: deleting?.name })}
        description={t('school.streams.deleteBody')}
        confirmLabel={t('common.delete')}
        pending={remove.isPending}
        onOpenChange={(open) => !open && setDeleting(null)}
        onConfirm={async () => {
          if (deleting) await remove.mutateAsync(deleting.id).catch(() => undefined)
          setDeleting(null)
        }}
      />
    </div>
  )
}

function StreamDialog({ stream, onClose }: { stream?: Stream; onClose: () => void }) {
  const { t } = useTranslation()
  const save = useSchoolMutation(
    (values: StreamValues) => (stream ? schoolApi.updateStream(stream.id, values) : schoolApi.createStream(values)),
    (s) => [schoolKeys.streams(s)],
  )
  const form = useForm<StreamValues>({ resolver: zodResolver(streamSchema), defaultValues: stream ?? { name: '', code: '' } })
  const { errors } = form.formState
  return (
    <FormDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title={stream ? t('school.streams.edit') : t('school.streams.add')}
      pending={save.isPending}
      error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await save.mutateAsync(values)
        onClose()
      })}
    >
      <FormField id="streamName" label={t('school.streams.name')} error={errors.name && t(errors.name.message ?? '')}>
        <Input id="streamName" placeholder="A" {...form.register('name')} />
      </FormField>
      <FormField id="streamCode" label={t('school.streams.code')} hint={t('school.streams.codeHint')}>
        <Input id="streamCode" className="uppercase" {...form.register('code')} />
      </FormField>
    </FormDialog>
  )
}
