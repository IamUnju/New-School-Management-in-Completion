import { useState } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import type { ColumnDef } from '@tanstack/react-table'
import { ArrowUpCircle, FileSpreadsheet, Search, UserPlus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { Label } from '@/components/ui/label'
import { DataTable } from '@/components/tables/DataTable'
import { PageHeader } from '@/components/forms/PageHeader'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { SchoolRequired } from '@/features/school/components/SchoolRequired'
import { useStudents } from '../hooks/useStudentQueries'
import { ClassSelect, YearSelect } from '../components/ClassSelect'
import { useDefaultYearId } from '../hooks/useDefaultYearId'
import { StudentAvatar, StudentStatusBadge } from '../components/StudentBits'
import { STUDENT_STATUSES, type StudentListItem, type StudentStatus } from '../types'

export default function StudentsPage() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  useDocumentTitle(t('nav.students'))
  return (
    <div className="grid gap-6">
      <PageHeader
        title={t('nav.students')}
        description={t('students.intro')}
        actions={(
          <>
            {can(Permissions.STUDENT_PROMOTE) && (
              <Button asChild variant="outline"><Link to="/admin/students/promotion"><ArrowUpCircle /> {t('students.promotion.title')}</Link></Button>
            )}
            {can(Permissions.STUDENT_IMPORT) && (
              <Button asChild variant="outline"><Link to="/admin/students/import"><FileSpreadsheet /> {t('students.import.title')}</Link></Button>
            )}
            {can(Permissions.STUDENT_ADMIT) && (
              <Button asChild><Link to="/admin/students/new"><UserPlus /> {t('students.admit')}</Link></Button>
            )}
          </>
        )}
      />
      <SchoolRequired>
        <StudentList />
      </SchoolRequired>
    </div>
  )
}

function StudentList() {
  const { t } = useTranslation()
  const defaultYear = useDefaultYearId()
  const [q, setQ] = useState('')
  const [chosenYear, setChosenYear] = useState<string>()
  const [classId, setClassId] = useState('')
  const [status, setStatus] = useState<StudentStatus | ''>('ACTIVE')
  const [page, setPage] = useState(0)
  const yearId = chosenYear ?? defaultYear
  const students = useStudents({
    q: q.trim() || undefined, academicYearId: yearId, classId: classId || undefined, status: status || undefined,
    page, size: 25,
  })

  const columns: ColumnDef<StudentListItem, unknown>[] = [
    {
      id: 'name', header: t('students.fields.name'),
      cell: ({ row }) => (
        <Link to={`/admin/students/${row.original.id}`} className="flex items-center gap-3 hover:underline">
          <StudentAvatar id={row.original.id} name={row.original.fullName} hasPhoto={row.original.hasPhoto} />
          <span>
            <span className="block font-medium">{row.original.fullName}</span>
            <span className="block text-xs text-muted-foreground">{row.original.admissionNumber}</span>
          </span>
        </Link>
      ),
    },
    {
      id: 'class', header: t('students.fields.class'),
      cell: ({ row }) => (
        <span className="text-sm">
          {row.original.className ?? '—'}
          {row.original.boarder && <span className="ml-1 text-xs text-muted-foreground">· {t('students.boarder')}</span>}
        </span>
      ),
    },
    { id: 'gender', header: t('students.fields.gender'), cell: ({ row }) => row.original.gender ? t(`students.gender.${row.original.gender}`) : '—' },
    {
      id: 'contact', header: t('students.fields.primaryContact'),
      cell: ({ row }) => row.original.primaryContactName ? (
        <span className="text-sm">
          <span className="block">{row.original.primaryContactName}</span>
          <a className="block text-xs text-muted-foreground" href={`tel:${row.original.primaryContactPhone}`}>{row.original.primaryContactPhone}</a>
        </span>
      ) : '—',
    },
    { id: 'status', header: t('students.fields.status'), cell: ({ row }) => <StudentStatusBadge status={row.original.status} /> },
  ]

  return (
    <div className="grid gap-4">
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <div className="grid gap-1">
          <Label htmlFor="stSearch">{t('students.search')}</Label>
          <div className="relative">
            <Search className="absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" />
            <Input id="stSearch" className="pl-9" placeholder={t('students.searchHint')} value={q}
                   onChange={(e) => { setQ(e.target.value); setPage(0) }} />
          </div>
        </div>
        <div className="grid gap-1">
          <Label htmlFor="stYear">{t('students.fields.academicYear')}</Label>
          <YearSelect id="stYear" value={yearId} onChange={(value) => { setChosenYear(value); setClassId(''); setPage(0) }} />
        </div>
        <div className="grid gap-1">
          <Label htmlFor="stClass">{t('students.fields.class')}</Label>
          <ClassSelect id="stClass" yearId={yearId} value={classId} activeOnly={false} placeholder={t('students.allClasses')}
                       onChange={(value) => { setClassId(value); setPage(0) }} />
        </div>
        <div className="grid gap-1">
          <Label htmlFor="stStatus">{t('students.fields.status')}</Label>
          <Select id="stStatus" value={status} onChange={(e) => { setStatus(e.target.value as StudentStatus | ''); setPage(0) }}>
            <option value="">{t('students.allStatuses')}</option>
            {STUDENT_STATUSES.map((value) => <option key={value} value={value}>{t(`students.status.${value}`)}</option>)}
          </Select>
        </div>
      </div>
      <DataTable columns={columns} page={students.data} isLoading={students.isLoading} onPageChange={setPage} />
    </div>
  )
}
