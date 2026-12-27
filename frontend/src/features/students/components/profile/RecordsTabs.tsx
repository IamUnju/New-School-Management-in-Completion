import { useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { ArrowRightLeft, Download, FileUp, Trash2 } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { SimpleTable } from '@/components/ui/simple-table'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { toast } from '@/core/hooks/useToast'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate, formatDateTime, todayIso } from '@/core/utils/format'
import { saveBlob, studentsApi } from '../../api/studentsApi'
import { useStudentMutation } from '../../hooks/useStudentMutation'
import { useStudentPart } from '../../hooks/useStudentQueries'
import { ClassSelect } from '../ClassSelect'
import { Stat } from '../StudentBits'
import { SubjectsCard } from './SubjectsCard'
import { disciplineSchema, medicalSchema, type DisciplineValues, type MedicalValues } from '../../validation/studentSchemas'
import {
  DOCUMENT_TYPES, MEDICAL_TYPES, type DocumentType, type Enrollment, type MedicalRecordType, type StudentProfile,
} from '../../types'

function useLocale() {
  const { i18n } = useTranslation()
  return i18n.language === 'en' ? 'en-TZ' : 'sw-TZ'
}

// ---------------------------------------------------------------- enrollment history and transfers

export function EnrollmentTab({ student }: { student: StudentProfile }) {
  const { t } = useTranslation()
  const locale = useLocale()
  const { can } = usePermissions()
  const enrollments = useStudentPart(student.id, 'enrollments', () => studentsApi.enrollments(student.id))
  const transfers = useStudentPart(student.id, 'transfers', () => studentsApi.transfers(student.id))
  const [transferring, setTransferring] = useState(false)
  const boarding = useStudentMutation((e: Enrollment) => studentsApi.updateEnrollment(student.id, e.id, { boarder: !e.boarder }))
  const active = student.currentEnrollment?.status === 'ACTIVE' ? student.currentEnrollment : undefined
  return (
    <div className="grid gap-4">
      {active && <SubjectsCard enrollmentId={active.id} />}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="font-medium">{t('students.enrollmentHistory')}</h3>
        {active && student.status === 'ACTIVE' && can(Permissions.STUDENT_TRANSFER) && (
          <Button variant="outline" onClick={() => setTransferring(true)}><ArrowRightLeft /> {t('students.transfer.title')}</Button>
        )}
      </div>
      <SimpleTable
        rows={enrollments.data} loading={enrollments.isLoading} rowKey={(e) => e.id} empty={t('common.noResults')}
        columns={[
          { key: 'year', header: t('students.fields.academicYear'), cell: (e) => e.academicYearName },
          { key: 'class', header: t('students.fields.class'), cell: (e) => e.className },
          { key: 'date', header: t('students.fields.enrollmentDate'), cell: (e) => formatDate(e.enrollmentDate, locale) },
          {
            key: 'boarder', header: t('students.fields.boarder'),
            cell: (e) => can(Permissions.STUDENT_MANAGE) && e.status === 'ACTIVE' ? (
              <Button size="sm" variant="ghost" disabled={boarding.isPending} onClick={() => boarding.mutate(e)}>
                {e.boarder ? t('students.boarder') : t('students.dayScholar')}
              </Button>
            ) : (e.boarder ? t('students.boarder') : t('students.dayScholar')),
          },
          {
            key: 'status', header: t('students.fields.status'),
            cell: (e) => <Badge variant={e.status === 'ACTIVE' ? 'success' : 'secondary'}>{t(`students.enrollmentStatus.${e.status}`)}</Badge>,
          },
        ]}
      />
      <h3 className="font-medium">{t('students.transfers')}</h3>
      <SimpleTable
        rows={transfers.data} loading={transfers.isLoading} rowKey={(x) => x.id} empty={t('students.noTransfers')}
        columns={[
          { key: 'date', header: t('students.fields.date'), cell: (x) => formatDate(x.transferDate, locale) },
          { key: 'from', header: t('students.transfer.from'), cell: (x) => x.fromClassName ?? '—' },
          { key: 'to', header: t('students.transfer.to'), cell: (x) => x.leftSchool ? t('students.transfer.leftSchool') : x.toClassName },
          { key: 'reason', header: t('students.fields.reason'), cell: (x) => x.reason ?? '—' },
        ]}
      />
      {transferring && active && <TransferDialog student={student} enrollment={active} onClose={() => setTransferring(false)} />}
    </div>
  )
}

function TransferDialog({ student, enrollment, onClose }: { student: StudentProfile; enrollment: Enrollment; onClose: () => void }) {
  const { t } = useTranslation()
  const [toClassId, setToClassId] = useState('')
  const [date, setDate] = useState(todayIso())
  const [reason, setReason] = useState('')
  const transfer = useStudentMutation(() => studentsApi.transfer(student.id, { toClassId, transferDate: date, reason: reason || undefined }))
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('students.transfer.title')}
                description={t('students.transfer.description', { name: student.fullName, className: enrollment.className })}
                pending={transfer.isPending} error={transfer.isError ? problemMessage(transfer.error, t('common.failed')) : null}
                onSubmit={async (e) => {
                  e.preventDefault()
                  if (!toClassId) return
                  await transfer.mutateAsync(undefined)
                  onClose()
                }}>
      <FormField id="trClass" label={t('students.transfer.to')}>
        <ClassSelect id="trClass" yearId={enrollment.academicYearId} value={toClassId} onChange={setToClassId} />
      </FormField>
      <FormField id="trDate" label={t('students.fields.date')}>
        <Input id="trDate" type="date" value={date} onChange={(e) => setDate(e.target.value)} />
      </FormField>
      <FormField id="trReason" label={t('students.fields.reason')}>
        <Textarea id="trReason" value={reason} onChange={(e) => setReason(e.target.value)} />
      </FormField>
    </FormDialog>
  )
}

// ---------------------------------------------------------------- documents

export function DocumentsTab({ student }: { student: StudentProfile }) {
  const { t } = useTranslation()
  const locale = useLocale()
  const { can } = usePermissions()
  const manage = can(Permissions.STUDENT_MANAGE)
  const documents = useStudentPart(student.id, 'documents', () => studentsApi.documents(student.id))
  const [type, setType] = useState<DocumentType>('BIRTH_CERTIFICATE')
  const input = useRef<HTMLInputElement>(null)
  const upload = useStudentMutation((file: File) => studentsApi.uploadDocument(student.id, type, file), 'students.uploaded')
  const remove = useStudentMutation((id: string) => studentsApi.deleteDocument(student.id, id), 'common.deleted')
  return (
    <div className="grid gap-4">
      {manage && (
        <div className="flex flex-wrap items-end gap-2">
          <FormField id="docType" label={t('students.fields.documentType')} className="min-w-56">
            <Select id="docType" value={type} onChange={(e) => setType(e.target.value as DocumentType)}>
              {DOCUMENT_TYPES.map((d) => <option key={d} value={d}>{t(`students.documentType.${d}`)}</option>)}
            </Select>
          </FormField>
          <input ref={input} type="file" accept="application/pdf,image/jpeg,image/png,image/webp" className="hidden"
                 onChange={(e) => {
                   const file = e.target.files?.[0]
                   if (file) upload.mutate(file)
                   e.target.value = ''
                 }} />
          <Button disabled={upload.isPending} onClick={() => input.current?.click()}>
            <FileUp /> {upload.isPending ? t('common.pleaseWait') : t('students.uploadDocument')}
          </Button>
          <p className="w-full text-xs text-muted-foreground">{t('students.documentHint')}</p>
        </div>
      )}
      <SimpleTable
        rows={documents.data} loading={documents.isLoading} rowKey={(d) => d.id} empty={t('students.noDocuments')}
        columns={[
          { key: 'type', header: t('students.fields.documentType'), cell: (d) => t(`students.documentType.${d.documentType}`) },
          { key: 'name', header: t('students.fields.fileName'), cell: (d) => <span className="break-all">{d.fileName}</span> },
          { key: 'date', header: t('students.fields.uploadedAt'), cell: (d) => formatDateTime(d.uploadedAt, locale) },
          {
            key: 'actions', header: '', className: 'text-right',
            cell: (d) => (
              <div className="flex justify-end gap-1">
                <Button size="icon" variant="ghost" aria-label={t('students.download')} onClick={async () => {
                  try {
                    saveBlob(await studentsApi.downloadDocument(student.id, d.id), d.fileName)
                  } catch (error) {
                    toast.error(problemMessage(error, t('common.failed')))
                  }
                }}><Download /></Button>
                {manage && (
                  <Button size="icon" variant="ghost" aria-label={t('common.delete')} disabled={remove.isPending}
                          onClick={() => remove.mutate(d.id)}><Trash2 /></Button>
                )}
              </div>
            ),
          },
        ]}
      />
    </div>
  )
}

// ---------------------------------------------------------------- medical

export function MedicalTab({ student }: { student: StudentProfile }) {
  const { t } = useTranslation()
  const locale = useLocale()
  const { can } = usePermissions()
  const manage = can(Permissions.STUDENT_MANAGE)
  const records = useStudentPart(student.id, 'medical', () => studentsApi.medical(student.id))
  const add = useStudentMutation((values: MedicalValues) => studentsApi.addMedical(student.id,
    { recordType: values.recordType as MedicalRecordType, description: values.description }))
  const remove = useStudentMutation((id: string) => studentsApi.deleteMedical(student.id, id), 'common.deleted')
  const form = useForm<MedicalValues>({ resolver: zodResolver(medicalSchema), defaultValues: { recordType: 'ALLERGY', description: '' } })
  return (
    <div className="grid gap-4">
      {manage && (
        <form noValidate className="grid gap-2 rounded-lg border p-3 sm:grid-cols-[12rem_1fr_auto] sm:items-end"
              onSubmit={form.handleSubmit(async (values) => { await add.mutateAsync(values); form.reset({ recordType: values.recordType, description: '' }) })}>
          <FormField id="mdType" label={t('students.fields.recordType')}>
            <Select id="mdType" {...form.register('recordType')}>
              {MEDICAL_TYPES.map((m) => <option key={m} value={m}>{t(`students.medicalType.${m}`)}</option>)}
            </Select>
          </FormField>
          <FormField id="mdDesc" label={t('students.fields.description')}
                     error={form.formState.errors.description?.message ? t(form.formState.errors.description.message) : undefined}>
            <Input id="mdDesc" {...form.register('description')} />
          </FormField>
          <Button type="submit" disabled={add.isPending}>{t('students.addRecord')}</Button>
        </form>
      )}
      <SimpleTable
        rows={records.data} loading={records.isLoading} rowKey={(m) => m.id} empty={t('students.noMedical')}
        columns={[
          { key: 'type', header: t('students.fields.recordType'), cell: (m) => <Badge variant="secondary">{t(`students.medicalType.${m.recordType}`)}</Badge> },
          { key: 'desc', header: t('students.fields.description'), cell: (m) => m.description },
          { key: 'date', header: t('students.fields.recordedAt'), cell: (m) => formatDate(m.recordedAt, locale) },
          {
            key: 'actions', header: '', className: 'text-right',
            cell: (m) => manage && (
              <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => remove.mutate(m.id)}><Trash2 /></Button>
            ),
          },
        ]}
      />
    </div>
  )
}

// ---------------------------------------------------------------- discipline

export function DisciplineTab({ student }: { student: StudentProfile }) {
  const { t } = useTranslation()
  const locale = useLocale()
  const { can } = usePermissions()
  const manage = can(Permissions.STUDENT_DISCIPLINE)
  const records = useStudentPart(student.id, 'discipline', () => studentsApi.discipline(student.id))
  const [adding, setAdding] = useState(false)
  const remove = useStudentMutation((id: string) => studentsApi.deleteDiscipline(student.id, id), 'common.deleted')
  return (
    <div className="grid gap-4">
      {manage && <Button className="justify-self-start" onClick={() => setAdding(true)}>{t('students.addIncident')}</Button>}
      <SimpleTable
        rows={records.data} loading={records.isLoading} rowKey={(r) => r.id} empty={t('students.noDiscipline')}
        columns={[
          { key: 'date', header: t('students.fields.incidentDate'), cell: (r) => formatDate(r.incidentDate, locale) },
          { key: 'desc', header: t('students.fields.description'), cell: (r) => r.description },
          { key: 'action', header: t('students.fields.actionTaken'), cell: (r) => r.actionTaken ?? '—' },
          {
            key: 'actions', header: '', className: 'text-right',
            cell: (r) => manage && (
              <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => remove.mutate(r.id)}><Trash2 /></Button>
            ),
          },
        ]}
      />
      {adding && <DisciplineDialog studentId={student.id} onClose={() => setAdding(false)} />}
    </div>
  )
}

function DisciplineDialog({ studentId, onClose }: { studentId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const add = useStudentMutation((values: DisciplineValues) => studentsApi.addDiscipline(studentId,
    { ...values, actionTaken: values.actionTaken || undefined }))
  const form = useForm<DisciplineValues>({
    resolver: zodResolver(disciplineSchema), defaultValues: { incidentDate: todayIso(), description: '', actionTaken: '' },
  })
  const { errors } = form.formState
  const err = (m?: string) => (m ? t(m) : undefined)
  return (
    <FormDialog open onOpenChange={(open) => !open && onClose()} title={t('students.addIncident')}
                pending={add.isPending} error={add.isError ? problemMessage(add.error, t('common.failed')) : null}
                onSubmit={form.handleSubmit(async (values) => { await add.mutateAsync(values); onClose() })}>
      <FormField id="dsDate" label={t('students.fields.incidentDate')} error={err(errors.incidentDate?.message)}>
        <Input id="dsDate" type="date" max={todayIso()} {...form.register('incidentDate')} />
      </FormField>
      <FormField id="dsDesc" label={t('students.fields.description')} error={err(errors.description?.message)}>
        <Textarea id="dsDesc" {...form.register('description')} />
      </FormField>
      <FormField id="dsAction" label={t('students.fields.actionTaken')}>
        <Textarea id="dsAction" {...form.register('actionTaken')} />
      </FormField>
    </FormDialog>
  )
}

// ---------------------------------------------------------------- attendance history

export function AttendanceTab({ student }: { student: StudentProfile }) {
  const { t } = useTranslation()
  const locale = useLocale()
  const attendance = useStudentPart(student.id, 'attendance', () => studentsApi.studentAttendance(student.id))
  const data = attendance.data
  const tone = { PRESENT: 'success', ABSENT: 'destructive', LATE: 'secondary', EXCUSED: 'outline' } as const
  return (
    <div className="grid gap-4">
      {data && (
        <>
          <p className="text-sm text-muted-foreground">{t('students.attendancePeriod', { from: formatDate(data.from, locale), to: formatDate(data.to, locale) })}</p>
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-5">
            <Stat label={t('students.attendance.rate')} value={data.attendanceRate == null ? '—' : `${data.attendanceRate}%`} />
            <Stat label={t('students.attendanceStatus.PRESENT')} value={data.present} tone="good" />
            <Stat label={t('students.attendanceStatus.ABSENT')} value={data.absent} tone="bad" />
            <Stat label={t('students.attendanceStatus.LATE')} value={data.late} tone="warn" />
            <Stat label={t('students.attendanceStatus.EXCUSED')} value={data.excused} />
          </div>
        </>
      )}
      <SimpleTable
        rows={data?.days} loading={attendance.isLoading} rowKey={(d) => d.date} empty={t('students.noAttendance')}
        columns={[
          { key: 'date', header: t('students.fields.date'), cell: (d) => formatDate(d.date, locale) },
          { key: 'status', header: t('students.fields.status'), cell: (d) => <Badge variant={tone[d.status]}>{t(`students.attendanceStatus.${d.status}`)}</Badge> },
          { key: 'class', header: t('students.fields.class'), cell: (d) => d.className ?? '—' },
          { key: 'remarks', header: t('students.fields.remarks'), cell: (d) => d.remarks ?? '—' },
        ]}
      />
    </div>
  )
}
