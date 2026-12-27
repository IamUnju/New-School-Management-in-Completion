import { useState } from 'react'
import { useForm, useWatch, type UseFormReturn } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { KeyRound, Pencil, Phone, Plus, Star, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { ConfirmDialog } from '@/components/dialogs/ConfirmDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { normalizeTzPhone } from '@/core/utils/format'
import { studentsApi } from '../../api/studentsApi'
import { useStudentMutation } from '../../hooks/useStudentMutation'
import { useGuardianSearch } from '../../hooks/useStudentQueries'
import { clean, guardianSchema, type GuardianValues } from '../../validation/studentSchemas'
import { RELATIONSHIPS, type GuardianLink, type Relationship, type StudentProfile } from '../../types'

export function GuardiansTab({ student }: { student: StudentProfile }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.STUDENT_MANAGE)
  const portal = manage && can(Permissions.USER_MANAGE)
  const [adding, setAdding] = useState(false)
  const [editing, setEditing] = useState<GuardianLink | null>(null)
  const [removing, setRemoving] = useState<GuardianLink | null>(null)
  const makePrimary = useStudentMutation((link: GuardianLink) => studentsApi.updateGuardianLink(student.id, link.guardianId,
    { relationship: link.relationship, primaryContact: true, feeResponsible: link.feeResponsible }))
  const unlink = useStudentMutation((link: GuardianLink) => studentsApi.unlinkGuardian(student.id, link.guardianId), 'common.deleted')
  const createPortal = useStudentMutation((link: GuardianLink) => studentsApi.guardianPortalAccount(link.guardianId), 'students.portalCreated')

  return (
    <div className="grid gap-3">
      {manage && (
        <Button className="justify-self-start" onClick={() => setAdding(true)}><Plus /> {t('students.addGuardian')}</Button>
      )}
      <div className="grid gap-3 md:grid-cols-2">
        {student.guardians.map((g) => (
          <Card key={g.linkId}>
            <CardContent className="grid gap-2 pt-6">
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div>
                  <p className="font-medium">{g.firstName} {g.lastName}</p>
                  <p className="text-sm text-muted-foreground">{t(`students.relationship.${g.relationship}`)}{g.occupation ? ` · ${g.occupation}` : ''}</p>
                </div>
                <div className="flex flex-wrap gap-1">
                  {g.primaryContact && <Badge>{t('students.fields.primaryContact')}</Badge>}
                  {g.feeResponsible && <Badge variant="secondary">{t('students.fields.feeResponsible')}</Badge>}
                  {g.hasPortalAccount && <Badge variant="success">{t('students.portal.hasAccount')}</Badge>}
                </div>
              </div>
              <a href={`tel:${g.phone}`} className="flex items-center gap-2 text-sm"><Phone className="size-4" /> {g.phone}</a>
              {g.email && <p className="text-sm text-muted-foreground">{g.email}</p>}
              {manage && (
                <div className="flex flex-wrap gap-1 pt-1">
                  <Button size="sm" variant="ghost" onClick={() => setEditing(g)}><Pencil /> {t('common.edit')}</Button>
                  {!g.primaryContact && (
                    <Button size="sm" variant="ghost" disabled={makePrimary.isPending} onClick={() => makePrimary.mutate(g)}>
                      <Star /> {t('students.makePrimary')}
                    </Button>
                  )}
                  {portal && !g.hasPortalAccount && (
                    <Button size="sm" variant="ghost" disabled={createPortal.isPending} onClick={() => createPortal.mutate(g)}>
                      <KeyRound /> {t('students.portal.parentCreate')}
                    </Button>
                  )}
                  {!g.primaryContact && student.guardians.length > 1 && (
                    <Button size="sm" variant="ghost" className="text-destructive" onClick={() => setRemoving(g)}>
                      <Trash2 /> {t('common.remove')}
                    </Button>
                  )}
                </div>
              )}
            </CardContent>
          </Card>
        ))}
      </div>
      {adding && <AddGuardianDialog student={student} onClose={() => setAdding(false)} />}
      {editing && <EditGuardianDialog studentId={student.id} link={editing} onClose={() => setEditing(null)} />}
      <ConfirmDialog open={Boolean(removing)} destructive title={t('students.removeGuardian')}
                     description={removing ? t('students.removeGuardianBody', { name: `${removing.firstName} ${removing.lastName}` }) : undefined}
                     pending={unlink.isPending}
                     onConfirm={async () => { if (removing) await unlink.mutateAsync(removing); setRemoving(null) }}
                     onOpenChange={(open) => !open && setRemoving(null)} />
    </div>
  )
}

function GuardianForm({ form, idPrefix, disabledNames }: {
  form: UseFormReturn<GuardianValues>; idPrefix: string; disabledNames?: boolean
}) {
  const { t } = useTranslation()
  const { errors } = form.formState
  const err = (m?: string) => (m ? t(m) : undefined)
  return (
    <div className="grid gap-3 sm:grid-cols-2">
      <FormField id={`${idPrefix}Phone`} label={t('students.fields.phone')} error={err(errors.phone?.message)}>
        <Input id={`${idPrefix}Phone`} type="tel" {...form.register('phone')} />
      </FormField>
      <FormField id={`${idPrefix}Rel`} label={t('students.fields.relationship')}>
        <Select id={`${idPrefix}Rel`} {...form.register('relationship')}>
          {RELATIONSHIPS.map((r) => <option key={r} value={r}>{t(`students.relationship.${r}`)}</option>)}
        </Select>
      </FormField>
      <FormField id={`${idPrefix}First`} label={t('students.fields.firstName')} error={err(errors.firstName?.message)}>
        <Input id={`${idPrefix}First`} disabled={disabledNames} {...form.register('firstName')} />
      </FormField>
      <FormField id={`${idPrefix}Last`} label={t('students.fields.lastName')} error={err(errors.lastName?.message)}>
        <Input id={`${idPrefix}Last`} disabled={disabledNames} {...form.register('lastName')} />
      </FormField>
      <FormField id={`${idPrefix}Email`} label={t('students.fields.email')} error={err(errors.email?.message)}>
        <Input id={`${idPrefix}Email`} type="email" disabled={disabledNames} {...form.register('email')} />
      </FormField>
      <FormField id={`${idPrefix}Job`} label={t('students.fields.occupation')}>
        <Input id={`${idPrefix}Job`} disabled={disabledNames} {...form.register('occupation')} />
      </FormField>
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" className="size-4 accent-primary" {...form.register('primaryContact')} /> {t('students.fields.primaryContact')}
      </label>
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" className="size-4 accent-primary" {...form.register('feeResponsible')} /> {t('students.fields.feeResponsible')}
      </label>
    </div>
  )
}

function AddGuardianDialog({ student, onClose }: { student: StudentProfile; onClose: () => void }) {
  const { t } = useTranslation()
  const form = useForm<GuardianValues>({
    resolver: zodResolver(guardianSchema),
    defaultValues: { firstName: '', lastName: '', phone: '', email: '', occupation: '', relationship: 'FATHER', primaryContact: false, feeResponsible: false },
  })
  const [existingId, setExistingId] = useState<string>()
  const phone = useWatch({ control: form.control, name: 'phone' })
  const normalized = normalizeTzPhone(phone ?? '')
  const matches = useGuardianSearch(normalized ?? '')
  const linked = new Set(student.guardians.map((g) => g.guardianId))
  const candidates = (matches.data?.content ?? []).filter((g) => !linked.has(g.id))
  const link = useStudentMutation((values: GuardianValues) => studentsApi.linkGuardian(student.id, {
    guardianId: existingId,
    guardian: existingId ? undefined : clean({ firstName: values.firstName, lastName: values.lastName, phone: values.phone, email: values.email, occupation: values.occupation }),
    relationship: values.relationship as Relationship, primaryContact: values.primaryContact, feeResponsible: values.feeResponsible,
  }))
  return (
    <FormDialog open wide onOpenChange={(open) => !open && onClose()} title={t('students.addGuardian')}
                pending={link.isPending} error={link.isError ? problemMessage(link.error, t('common.failed')) : null}
                onSubmit={form.handleSubmit(async (values) => { await link.mutateAsync(values); onClose() })}>
      {!existingId && candidates.length > 0 && (
        <div className="grid gap-2 rounded-md bg-muted/50 p-2 text-sm">
          <p className="text-muted-foreground">{t('students.guardianMatches')}</p>
          {candidates.map((g) => (
            <Button key={g.id} type="button" size="sm" variant="outline" className="justify-start" onClick={() => {
              setExistingId(g.id)
              form.setValue('firstName', g.firstName, { shouldValidate: true })
              form.setValue('lastName', g.lastName, { shouldValidate: true })
              form.setValue('email', g.email ?? '')
              form.setValue('occupation', g.occupation ?? '')
            }}>{g.firstName} {g.lastName} · {g.phone}</Button>
          ))}
        </div>
      )}
      <GuardianForm form={form} idPrefix="ag" disabledNames={Boolean(existingId)} />
    </FormDialog>
  )
}

function EditGuardianDialog({ studentId, link, onClose }: { studentId: string; link: GuardianLink; onClose: () => void }) {
  const { t } = useTranslation()
  const form = useForm<GuardianValues>({
    resolver: zodResolver(guardianSchema),
    defaultValues: {
      firstName: link.firstName, lastName: link.lastName, phone: link.phone, email: link.email ?? '',
      occupation: link.occupation ?? '', relationship: link.relationship, primaryContact: link.primaryContact,
      feeResponsible: link.feeResponsible,
    },
  })
  const save = useStudentMutation(async (values: GuardianValues) => {
    await studentsApi.updateGuardian(link.guardianId, clean({
      firstName: values.firstName, lastName: values.lastName, phone: values.phone, email: values.email,
      occupation: values.occupation, address: link.address,
    }))
    return studentsApi.updateGuardianLink(studentId, link.guardianId, {
      relationship: values.relationship as Relationship, primaryContact: values.primaryContact || link.primaryContact,
      feeResponsible: values.feeResponsible,
    })
  })
  return (
    <FormDialog open wide onOpenChange={(open) => !open && onClose()} title={t('students.editGuardian')}
                description={t('students.editGuardianHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={form.handleSubmit(async (values) => { await save.mutateAsync(values); onClose() })}>
      <GuardianForm form={form} idPrefix="eg" />
    </FormDialog>
  )
}
