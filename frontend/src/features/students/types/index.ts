export type Gender = 'MALE' | 'FEMALE'
export type StudentStatus = 'ACTIVE' | 'GRADUATED' | 'TRANSFERRED_OUT' | 'DROPPED' | 'SUSPENDED'
export type EnrollmentStatus = 'ACTIVE' | 'PROMOTED' | 'REPEATED' | 'GRADUATED' | 'TRANSFERRED' | 'WITHDRAWN'
export type Relationship = 'FATHER' | 'MOTHER' | 'GUARDIAN' | 'BROTHER' | 'SISTER' | 'UNCLE' | 'AUNT' | 'GRANDPARENT' | 'SPONSOR' | 'OTHER'
export type AttendanceStatus = 'PRESENT' | 'ABSENT' | 'LATE' | 'EXCUSED'
export type DocumentType = 'BIRTH_CERTIFICATE' | 'PREVIOUS_RESULTS' | 'TRANSFER_LETTER' | 'MEDICAL_REPORT' | 'PASSPORT_PHOTO' | 'OTHER'
export type MedicalRecordType = 'ALLERGY' | 'CONDITION' | 'VACCINATION' | 'MEDICATION' | 'OTHER'
export type PromotionDecision = 'PROMOTE' | 'REPEAT' | 'GRADUATE' | 'WITHDRAW'

export const GENDERS: Gender[] = ['MALE', 'FEMALE']
export const STUDENT_STATUSES: StudentStatus[] = ['ACTIVE', 'SUSPENDED', 'GRADUATED', 'TRANSFERRED_OUT', 'DROPPED']
export const RELATIONSHIPS: Relationship[] = ['MOTHER', 'FATHER', 'GUARDIAN', 'GRANDPARENT', 'BROTHER', 'SISTER', 'UNCLE', 'AUNT', 'SPONSOR', 'OTHER']
export const ATTENDANCE_STATUSES: AttendanceStatus[] = ['PRESENT', 'ABSENT', 'LATE', 'EXCUSED']
export const DOCUMENT_TYPES: DocumentType[] = ['BIRTH_CERTIFICATE', 'PREVIOUS_RESULTS', 'TRANSFER_LETTER', 'MEDICAL_REPORT', 'PASSPORT_PHOTO', 'OTHER']
export const MEDICAL_TYPES: MedicalRecordType[] = ['ALLERGY', 'CONDITION', 'VACCINATION', 'MEDICATION', 'OTHER']
export const PROMOTION_DECISIONS: PromotionDecision[] = ['PROMOTE', 'REPEAT', 'GRADUATE', 'WITHDRAW']

export interface Address {
  address?: string
  region?: string
  district?: string
  ward?: string
}

export interface GuardianLink {
  linkId: string
  guardianId: string
  firstName: string
  lastName: string
  phone: string
  email?: string
  occupation?: string
  address?: string
  relationship: Relationship
  primaryContact: boolean
  feeResponsible: boolean
  hasPortalAccount: boolean
}

export interface Guardian {
  id: string
  firstName: string
  lastName: string
  phone: string
  email?: string
  occupation?: string
  address?: string
  hasPortalAccount: boolean
  studentCount: number
}

export interface Enrollment {
  id: string
  academicYearId: string
  academicYearName?: string
  classId: string
  className?: string
  combinationId?: string
  boarder: boolean
  enrollmentDate: string
  status: EnrollmentStatus
}

export interface StudentListItem {
  id: string
  admissionNumber: string
  firstName: string
  middleName?: string
  lastName: string
  fullName: string
  gender?: Gender
  dateOfBirth?: string
  status: StudentStatus
  hasPhoto: boolean
  classId?: string
  className?: string
  enrollmentStatus?: EnrollmentStatus
  boarder?: boolean
  primaryContactName?: string
  primaryContactPhone?: string
}

export interface StudentProfile {
  id: string
  admissionNumber: string
  firstName: string
  middleName?: string
  lastName: string
  fullName: string
  gender?: Gender
  dateOfBirth?: string
  nationality?: string
  admissionDate?: string
  status: StudentStatus
  hasPhoto: boolean
  hasPortalAccount: boolean
  createdAt: string
  address?: Address
  currentEnrollment?: Enrollment
  guardians: GuardianLink[]
}

export interface Transfer {
  id: string
  fromClassId?: string
  fromClassName?: string
  toClassId?: string
  toClassName?: string
  transferDate: string
  reason?: string
  leftSchool: boolean
}

export interface StudentDocument {
  id: string
  documentType: DocumentType
  fileName: string
  uploadedAt: string
}

export interface MedicalRecord {
  id: string
  recordType: MedicalRecordType
  description: string
  recordedAt: string
}

export interface DisciplinaryRecord {
  id: string
  incidentDate: string
  description: string
  actionTaken?: string
}

export interface AttendanceEntry {
  studentId: string
  admissionNumber: string
  fullName: string
  gender?: Gender
  status?: AttendanceStatus
  remarks?: string
}

export interface AttendanceRegister {
  classId: string
  className: string
  date: string
  taken: boolean
  canTake: boolean
  counts: { total: number; present: number; absent: number; late: number; excused: number; unmarked: number }
  entries: AttendanceEntry[]
}

export interface StudentAttendance {
  from: string
  to: string
  present: number
  absent: number
  late: number
  excused: number
  attendanceRate?: number
  days: { date: string; status: AttendanceStatus; remarks?: string; classId: string; className?: string }[]
}

export interface PromotionRow {
  studentId: string
  admissionNumber: string
  fullName: string
  currentClassId: string
  currentClassName: string
  gradeLevelId: string
  gradeLevelName?: string
  finalGrade: boolean
  decision: PromotionDecision
  targetClassId?: string
  targetClassName?: string
  problem?: 'ALREADY_ENROLLED' | 'NO_TARGET_CLASS' | 'FINAL_GRADE'
}

export interface PromotionPreview {
  fromAcademicYearId: string
  fromAcademicYearName: string
  toAcademicYearId: string
  toAcademicYearName: string
  rows: PromotionRow[]
  targetClasses: { classId: string; name: string; gradeLevelId: string }[]
}

export interface PromotionResult {
  promoted: number
  repeated: number
  graduated: number
  withdrawn: number
  skipped: number
  skippedStudents: { studentId: string; fullName: string; reason: string }[]
}

export interface ImportReport {
  totalRows: number
  validRows: number
  committed: boolean
  studentsCreated: number
  guardiansCreated: number
  guardiansReused: number
  errors: { row: number; column?: string; message: string }[]
}

export interface GuardianInput {
  firstName: string
  lastName: string
  phone: string
  email?: string
  occupation?: string
  address?: string
}

export interface GuardianLinkInput {
  guardianId?: string
  guardian?: GuardianInput
  relationship: Relationship
  primaryContact: boolean
  feeResponsible: boolean
}

export interface StudentDetailsInput {
  firstName: string
  middleName?: string
  lastName: string
  gender?: Gender
  dateOfBirth?: string
  nationality?: string
  admissionDate?: string
}

export interface AdmitStudentInput {
  student: StudentDetailsInput
  admissionNumber?: string
  classId: string
  boarder: boolean
  address?: Address
  guardians: GuardianLinkInput[]
}

export interface StudentFilter {
  q?: string
  academicYearId?: string
  classId?: string
  gradeLevelId?: string
  status?: StudentStatus
  gender?: Gender
  page?: number
  size?: number
  sort?: string
}
