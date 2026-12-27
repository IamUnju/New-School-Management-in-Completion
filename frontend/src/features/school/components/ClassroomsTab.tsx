import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { Pencil, Plus, Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { ConfirmDialog } from '@/components/dialogs/ConfirmDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { schoolApi } from '../api/schoolApi'
import { schoolKeys, useClassrooms, useSchoolMutation } from '../hooks/useSchoolQueries'
import { classroomSchema, type ClassroomValues } from '../validation/schoolSchemas'
import { ROOM_TYPES, type Classroom } from '../types'

export function ClassroomsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const editable = can(Permissions.ACADEMIC_STRUCTURE_MANAGE)
  const rooms = useClassrooms()
  const remove = useSchoolMutation(schoolApi.deleteClassroom, (s) => [schoolKeys.classrooms(s)], 'common.deleted')
  const [editing, setEditing] = useState<Classroom | 'new' | null>(null)
  const [deleting, setDeleting] = useState<Classroom | null>(null)

  return (
    <div className="grid gap-4">
      {editable && (
        <div>
          <Button onClick={() => setEditing('new')}><Plus /> {t('school.rooms.add')}</Button>
        </div>
      )}
      <SimpleTable
        rows={rooms.data}
        loading={rooms.isLoading}
        rowKey={(row) => row.id}
        empty={t('common.noResults')}
        columns={[
          { key: 'code', header: t('school.rooms.code'), cell: (row) => <span className="font-mono">{row.code}</span> },
          { key: 'name', header: t('school.rooms.name'), cell: (row) => row.name },
          { key: 'type', header: t('school.rooms.type'), cell: (row) => t(`school.roomTypes.${row.roomType}`) },
          { key: 'capacity', header: t('school.rooms.capacity'), cell: (row) => row.capacity ?? '—' },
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
      {editing && <RoomDialog room={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} />}
      <ConfirmDialog
        open={Boolean(deleting)}
        destructive
        title={t('school.rooms.deleteTitle', { name: deleting?.name })}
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

function RoomDialog({ room, onClose }: { room?: Classroom; onClose: () => void }) {
  const { t } = useTranslation()
  const save = useSchoolMutation(
    (values: ClassroomValues) => (room ? schoolApi.updateClassroom(room.id, values) : schoolApi.createClassroom(values)),
    (s) => [schoolKeys.classrooms(s)],
  )
  const form = useForm<ClassroomValues>({
    resolver: zodResolver(classroomSchema),
    defaultValues: room ?? { name: '', code: '', roomType: 'CLASSROOM' },
  })
  const { errors } = form.formState
  return (
    <FormDialog
      open
      onOpenChange={(open) => !open && onClose()}
      title={room ? t('school.rooms.edit') : t('school.rooms.add')}
      pending={save.isPending}
      error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await save.mutateAsync(values)
        onClose()
      })}
    >
      <div className="grid grid-cols-[1fr_8rem] gap-3">
        <FormField id="roomName" label={t('school.rooms.name')} error={errors.name && t(errors.name.message ?? '')}>
          <Input id="roomName" {...form.register('name')} />
        </FormField>
        <FormField id="roomCode" label={t('school.rooms.code')} error={errors.code && t(errors.code.message ?? '')}>
          <Input id="roomCode" className="uppercase" {...form.register('code')} />
        </FormField>
      </div>
      <div className="grid grid-cols-[1fr_8rem] gap-3">
        <FormField id="roomType" label={t('school.rooms.type')}>
          <Select id="roomType" {...form.register('roomType')}>
            {ROOM_TYPES.map((type) => <option key={type} value={type}>{t(`school.roomTypes.${type}`)}</option>)}
          </Select>
        </FormField>
        <FormField id="roomCapacity" label={t('school.rooms.capacity')} error={errors.capacity && t(errors.capacity.message ?? '')}>
          <Input id="roomCapacity" type="number" min={1} {...form.register('capacity', { setValueAs: (v) => (v === '' ? undefined : Number(v)) })} />
        </FormField>
      </div>
    </FormDialog>
  )
}
