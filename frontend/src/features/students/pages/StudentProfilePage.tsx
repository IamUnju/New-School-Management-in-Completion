import { useRef, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, Camera, KeyRound, LogOut, Pause, Pencil, Play, UserPlus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Skeleton } from '@/components/ui/skeleton'
import { Tabs } from '@/components/ui/tabs'
import { ConfirmDialog } from '@/components/dialogs/ConfirmDialog'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate } from '@/core/utils/format'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { studentsApi } from '../api/studentsApi'
import { useStudent } from '../hooks/useStudentQueries'
import { useStudentMutation } from '../hooks/useStudentMutation'
import { StudentAvatar, StudentStatusBadge } from '../components/StudentBits'
import { StudentFeesTab } from '@/features/finance'
import { StudentResultsTab } from '@/features/examinations'
import { GuardiansTab } from '../components/profile/GuardiansTab'
import { AttendanceTab, DisciplineTab, DocumentsTab, EnrollmentTab, MedicalTab } from '../components/profile/RecordsTabs'
import {
  EditAddressDialog, EditDetailsDialog, EnrollDialog, LeaveSchoolDialog, StudentPortalDialog,
} from '../components/profile/StudentDialogs'
import type { StudentProfile } from '../types'

type Tab = 'details' | 'guardians' | 'enrollment' | 'fees' | 'results' | 'documents' | 'medical' | 'attendance' | 'discipline'
type Dialog = 'details' | 'address' | 'leave' | 'enroll' | 'portal' | 'suspend' | null

export default function StudentProfilePage() {
  const { id = '' } = useParams()
  const { t } = useTranslation()
  const student = useStudent(id)
  useDocumentTitle(student.data?.fullName ?? t('nav.students'))
  return (
    <div className="grid gap-6">
      <Link to="/admin/students" className="flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground">
        <ArrowLeft className="size-4" /> {t('nav.students')}
      </Link>
      <SchoolRequired>
        {student.isLoading ? <Skeleton className="h-40" />
          : student.data ? <Profile student={student.data} />
            : <p className="text-muted-foreground">{t('students.notFound')}</p>}
      </SchoolRequired>
    </div>
  )
}

function Profile({ student }: { student: StudentProfile }) {
  const { t, i18n } = useTranslation()
  const locale = i18n.language === 'en' ? 'en-TZ' : 'sw-TZ'
  const { can } = usePermissions()
  const [params, setParams] = useSearchParams()
  const [dialog, setDialog] = useState<Dialog>(null)
  const [photoVersion, setPhotoVersion] = useState('0')
  const photoInput = useRef<HTMLInputElement>(null)
  const manage = can(Permissions.STUDENT_MANAGE)
  const left = ['GRADUATED', 'TRANSFERRED_OUT', 'DROPPED'].includes(student.status)
  const upload = useStudentMutation((file: File) => studentsApi.uploadPhoto(student.id, file), 'students.photoSaved')
  const suspend = useStudentMutation(() => studentsApi.changeStatus(student.id,
    { status: student.status === 'SUSPENDED' ? 'ACTIVE' : 'SUSPENDED' }))

  const tabs: { value: Tab; label: string }[] = [
    { value: 'details', label: t('students.tabs.details') },
    { value: 'guardians', label: t('students.tabs.guardians') },
    { value: 'enrollment', label: t('students.tabs.enrollment') },
    ...(can(Permissions.FINANCE_VIEW) ? [{ value: 'fees' as const, label: t('students.tabs.fees') }] : []),
    ...(can(Permissions.EXAMINATION_VIEW) ? [{ value: 'results' as const, label: t('students.tabs.results') }] : []),
    { value: 'documents', label: t('students.tabs.documents') },
    ...(can(Permissions.STUDENT_MEDICAL_VIEW) ? [{ value: 'medical' as const, label: t('students.tabs.medical') }] : []),
    ...(can(Permissions.ATTENDANCE_VIEW) ? [{ value: 'attendance' as const, label: t('students.tabs.attendance') }] : []),
    { value: 'discipline', label: t('students.tabs.discipline') },
  ]
  const requested = params.get('tab') as Tab | null
  const tab: Tab = tabs.some((x) => x.value === requested) ? requested! : 'details'
  const enrollment = student.currentEnrollment

  return (
    <div className="grid gap-6">
      <Card>
        <CardContent className="flex flex-wrap items-center gap-4 pt-6">
          <div className="relative">
            <StudentAvatar id={student.id} name={student.fullName} hasPhoto={student.hasPhoto} version={photoVersion} size="lg" />
            {manage && (
              <>
                <input ref={photoInput} type="file" accept="image/jpeg,image/png,image/webp" className="hidden"
                       onChange={async (e) => {
                         const file = e.target.files?.[0]
                         e.target.value = ''
                         if (!file) return
                         await upload.mutateAsync(file)
                         setPhotoVersion(String(Date.now()))
                       }} />
                <Button size="icon" variant="outline" className="absolute -bottom-1 -right-1 size-8 rounded-full"
                        aria-label={t('students.changePhoto')} disabled={upload.isPending} onClick={() => photoInput.current?.click()}>
                  <Camera />
                </Button>
              </>
            )}
          </div>
          <div className="min-w-0 flex-1">
            <h1 className="text-2xl font-semibold">{student.fullName}</h1>
            <p className="text-sm text-muted-foreground">
              {student.admissionNumber}
              {enrollment && ` · ${enrollment.className} (${enrollment.academicYearName})`}
              {enrollment?.boarder && ` · ${t('students.boarder')}`}
            </p>
            <div className="mt-1"><StudentStatusBadge status={student.status} /></div>
          </div>
          <div className="flex flex-wrap gap-2">
            {manage && !left && (
              <Button variant="outline" onClick={() => setDialog('suspend')}>
                {student.status === 'SUSPENDED' ? <><Play /> {t('students.reinstate')}</> : <><Pause /> {t('students.suspend')}</>}
              </Button>
            )}
            {can(Permissions.STUDENT_TRANSFER) && !left && (
              <Button variant="outline" onClick={() => setDialog('leave')}><LogOut /> {t('students.leave.title')}</Button>
            )}
            {can(Permissions.STUDENT_ADMIT) && (left || !enrollment || enrollment.status !== 'ACTIVE') && student.status !== 'GRADUATED' && (
              <Button onClick={() => setDialog('enroll')}><UserPlus /> {t('students.enroll.title')}</Button>
            )}
            {manage && can(Permissions.USER_MANAGE) && !student.hasPortalAccount && (
              <Button variant="outline" onClick={() => setDialog('portal')}><KeyRound /> {t('students.portal.studentCreate')}</Button>
            )}
          </div>
        </CardContent>
      </Card>

      <Tabs items={tabs} value={tab} onChange={(value) => setParams({ tab: value }, { replace: true })} />

      {tab === 'details' && (
        <div className="grid gap-4 lg:grid-cols-2">
          <Card>
            <CardHeader className="flex-row items-center justify-between">
              <CardTitle>{t('students.sections.student')}</CardTitle>
              {manage && <Button size="sm" variant="ghost" onClick={() => setDialog('details')}><Pencil /> {t('common.edit')}</Button>}
            </CardHeader>
            <CardContent>
              <dl className="grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
                <Detail label={t('students.fields.gender')} value={student.gender ? t(`students.gender.${student.gender}`) : undefined} />
                <Detail label={t('students.fields.dateOfBirth')} value={student.dateOfBirth && formatDate(student.dateOfBirth, locale)} />
                <Detail label={t('students.fields.nationality')} value={student.nationality} />
                <Detail label={t('students.fields.admissionDate')} value={student.admissionDate && formatDate(student.admissionDate, locale)} />
                <Detail label={t('students.fields.admissionNumber')} value={student.admissionNumber} />
                <Detail label={t('students.portal.label')} value={student.hasPortalAccount ? t('common.yes') : t('common.no')} />
              </dl>
            </CardContent>
          </Card>
          <Card>
            <CardHeader className="flex-row items-center justify-between">
              <CardTitle>{t('students.sections.address')}</CardTitle>
              {manage && <Button size="sm" variant="ghost" onClick={() => setDialog('address')}><Pencil /> {t('common.edit')}</Button>}
            </CardHeader>
            <CardContent>
              <dl className="grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
                <Detail label={t('students.fields.region')} value={student.address?.region} />
                <Detail label={t('students.fields.district')} value={student.address?.district} />
                <Detail label={t('students.fields.ward')} value={student.address?.ward} />
                <Detail label={t('students.fields.address')} value={student.address?.address} />
              </dl>
            </CardContent>
          </Card>
        </div>
      )}
      {tab === 'guardians' && <GuardiansTab student={student} />}
      {tab === 'enrollment' && <EnrollmentTab student={student} />}
      {tab === 'fees' && <StudentFeesTab student={student} />}
      {tab === 'results' && <StudentResultsTab studentId={student.id} />}
      {tab === 'documents' && <DocumentsTab student={student} />}
      {tab === 'medical' && <MedicalTab student={student} />}
      {tab === 'attendance' && <AttendanceTab student={student} />}
      {tab === 'discipline' && <DisciplineTab student={student} />}

      {dialog === 'details' && <EditDetailsDialog student={student} onClose={() => setDialog(null)} />}
      {dialog === 'address' && <EditAddressDialog student={student} onClose={() => setDialog(null)} />}
      {dialog === 'leave' && <LeaveSchoolDialog student={student} onClose={() => setDialog(null)} />}
      {dialog === 'enroll' && <EnrollDialog student={student} onClose={() => setDialog(null)} />}
      {dialog === 'portal' && <StudentPortalDialog student={student} onClose={() => setDialog(null)} />}
      <ConfirmDialog open={dialog === 'suspend'} destructive={student.status !== 'SUSPENDED'}
                     title={student.status === 'SUSPENDED' ? t('students.reinstate') : t('students.suspend')}
                     description={t(student.status === 'SUSPENDED' ? 'students.reinstateBody' : 'students.suspendBody', { name: student.fullName })}
                     pending={suspend.isPending}
                     onConfirm={async () => { await suspend.mutateAsync(undefined); setDialog(null) }}
                     onOpenChange={(open) => !open && setDialog(null)} />
    </div>
  )
}

function Detail({ label, value }: { label: string; value?: string | null }) {
  return (
    <div>
      <dt className="text-muted-foreground">{label}</dt>
      <dd className="font-medium">{value || '—'}</dd>
    </div>
  )
}
