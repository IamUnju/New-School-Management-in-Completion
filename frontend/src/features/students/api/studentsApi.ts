import { apiDelete, apiGet, apiGetPage, apiPost, apiPut, axiosClient } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { ApiResponse, PageResponse } from '@/core/api/types'
import type {
  Address, AdmitStudentInput, AttendanceRegister, AttendanceStatus, DisciplinaryRecord, DocumentType, Enrollment,
  Guardian, GuardianInput, GuardianLink, GuardianLinkInput, ImportReport, MedicalRecord, MedicalRecordType,
  PromotionDecision, PromotionPreview, PromotionResult, Relationship, StudentAttendance, StudentDetailsInput,
  StudentDocument, StudentFilter, StudentListItem, StudentProfile, Transfer,
} from '../types'

const s = endpoints.students

const multipart = { headers: { 'Content-Type': 'multipart/form-data' } }

function fileForm(file: File) {
  const form = new FormData()
  form.append('file', file)
  return form
}

/** Downloads an authenticated file as a Blob (photos, documents, templates). */
async function blob(url: string): Promise<Blob> {
  const response = await axiosClient.get<Blob>(url, { responseType: 'blob' })
  return response.data
}

export interface PromotionInput {
  fromAcademicYearId: string
  toAcademicYearId: string
  gradeLevelId?: string
  decisions?: { studentId: string; decision: PromotionDecision; targetClassId?: string }[]
}

export const studentsApi = {
  search: (filter: StudentFilter) => apiGetPage<PageResponse<StudentListItem>>(s.list, { params: filter }),
  get: (id: string) => apiGet<StudentProfile>(s.student(id)),
  admit: (body: AdmitStudentInput) => apiPost<StudentProfile>(s.list, body),
  update: (id: string, body: StudentDetailsInput) => apiPut<StudentProfile>(s.student(id), body),
  updateAddress: (id: string, body: Address) => apiPut<StudentProfile>(`${s.student(id)}/address`, body),
  changeStatus: (id: string, body: { status: 'ACTIVE' | 'SUSPENDED'; reason?: string }) =>
    apiPost<StudentProfile>(`${s.student(id)}/status`, body),
  leave: (id: string, body: { outcome: 'TRANSFERRED_OUT' | 'DROPPED'; date?: string; reason: string }) =>
    apiPost<StudentProfile>(`${s.student(id)}/leave`, body),
  createPortalAccount: (id: string, body: { username?: string; password: string }) =>
    apiPost<StudentProfile>(`${s.student(id)}/portal-account`, body),

  // photo
  uploadPhoto: (id: string, file: File) => apiPut<StudentProfile>(`${s.student(id)}/photo`, fileForm(file), multipart),
  deletePhoto: (id: string) => apiDelete(`${s.student(id)}/photo`),
  photo: (id: string) => blob(`${s.student(id)}/photo`),

  // guardians
  linkGuardian: (id: string, body: GuardianLinkInput) => apiPost<GuardianLink[]>(`${s.student(id)}/guardians`, body),
  updateGuardianLink: (id: string, guardianId: string, body: { relationship: Relationship; primaryContact: boolean; feeResponsible: boolean }) =>
    apiPut<GuardianLink[]>(`${s.student(id)}/guardians/${guardianId}`, body),
  unlinkGuardian: async (id: string, guardianId: string) => {
    const response = await axiosClient.delete<ApiResponse<GuardianLink[]>>(`${s.student(id)}/guardians/${guardianId}`)
    return response.data.data
  },
  searchGuardians: (q: string) => apiGetPage<PageResponse<Guardian>>(s.guardians, { params: { q, size: 8 } }),
  updateGuardian: (guardianId: string, body: GuardianInput) => apiPut<Guardian>(s.guardian(guardianId), body),
  guardianPortalAccount: (guardianId: string) => apiPost<Guardian>(`${s.guardian(guardianId)}/portal-account`, {}),

  // enrollments and transfers
  enrollments: (id: string) => apiGet<Enrollment[]>(`${s.student(id)}/enrollments`),
  enroll: (id: string, body: { classId: string; boarder: boolean; enrollmentDate?: string }) =>
    apiPost<Enrollment[]>(`${s.student(id)}/enrollments`, body),
  updateEnrollment: (id: string, enrollmentId: string, body: { boarder: boolean }) =>
    apiPut<Enrollment[]>(`${s.student(id)}/enrollments/${enrollmentId}`, body),
  transfers: (id: string) => apiGet<Transfer[]>(`${s.student(id)}/transfers`),
  transfer: (id: string, body: { toClassId: string; transferDate?: string; reason?: string }) =>
    apiPost<Transfer[]>(`${s.student(id)}/transfers`, body),

  // documents
  documents: (id: string) => apiGet<StudentDocument[]>(`${s.student(id)}/documents`),
  uploadDocument: (id: string, documentType: DocumentType, file: File) =>
    apiPost<StudentDocument>(`${s.student(id)}/documents`, fileForm(file), { ...multipart, params: { documentType } }),
  downloadDocument: (id: string, documentId: string) => blob(`${s.student(id)}/documents/${documentId}`),
  deleteDocument: (id: string, documentId: string) => apiDelete(`${s.student(id)}/documents/${documentId}`),

  // medical and discipline
  medical: (id: string) => apiGet<MedicalRecord[]>(`${s.student(id)}/medical-records`),
  addMedical: (id: string, body: { recordType: MedicalRecordType; description: string }) =>
    apiPost<MedicalRecord>(`${s.student(id)}/medical-records`, body),
  deleteMedical: (id: string, recordId: string) => apiDelete(`${s.student(id)}/medical-records/${recordId}`),
  discipline: (id: string) => apiGet<DisciplinaryRecord[]>(`${s.student(id)}/disciplinary-records`),
  addDiscipline: (id: string, body: { incidentDate: string; description: string; actionTaken?: string }) =>
    apiPost<DisciplinaryRecord>(`${s.student(id)}/disciplinary-records`, body),
  deleteDiscipline: (id: string, recordId: string) => apiDelete(`${s.student(id)}/disciplinary-records/${recordId}`),

  // attendance
  studentAttendance: (id: string, from?: string, to?: string) =>
    apiGet<StudentAttendance>(`${s.student(id)}/attendance`, { params: { from, to } }),
  register: (classId: string, date: string) => apiGet<AttendanceRegister>(s.attendanceRegister, { params: { classId, date } }),
  saveRegister: (body: { classId: string; date: string; entries: { studentId: string; status: AttendanceStatus; remarks?: string }[] }) =>
    apiPost<AttendanceRegister>(s.attendanceRegister, body),

  // promotion and import
  previewPromotion: (body: PromotionInput) => apiPost<PromotionPreview>(s.promotionPreview, body),
  promote: (body: PromotionInput) => apiPost<PromotionResult>(s.promotions, body),
  importFile: (file: File, commit: boolean, academicYearId?: string) =>
    apiPost<ImportReport>(s.import, fileForm(file), { ...multipart, params: { commit, academicYearId } }),
  importTemplate: () => blob(s.importTemplate),
}

/** Saves a Blob as a file in the browser. */
export function saveBlob(data: Blob, filename: string) {
  const url = URL.createObjectURL(data)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
