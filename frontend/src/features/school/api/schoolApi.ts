import { apiDelete, apiGet, apiGetPage, apiPost, apiPut } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { PageResponse } from '@/core/api/types'
import type {
  AcademicYear, AcademicYearInput, Classroom, EducationLevel, OnboardSchoolInput, OnboardSchoolResult, RoomType, School,
  SchoolClass, SchoolDetails, Setting, Stream, TermInput,
} from '../types'

export const schoolApi = {
  // current school
  current: () => apiGet<School>(endpoints.core.school),
  update: (body: SchoolDetails) => apiPut<School>(endpoints.core.school, body),
  settings: () => apiGet<Setting[]>(endpoints.core.settings),
  saveSettings: (body: Setting[]) => apiPut<Setting[]>(endpoints.core.settings, body),

  // calendar
  academicYears: () => apiGet<AcademicYear[]>(endpoints.core.academicYears),
  createYear: (body: AcademicYearInput) => apiPost<AcademicYear>(endpoints.core.academicYears, body),
  updateYear: (id: string, body: AcademicYearInput) => apiPut<AcademicYear>(endpoints.core.academicYear(id), body),
  activateYear: (id: string) => apiPost<AcademicYear>(`${endpoints.core.academicYear(id)}/activate`),
  closeYear: (id: string) => apiPost<AcademicYear>(`${endpoints.core.academicYear(id)}/close`),
  addTerm: (yearId: string, body: TermInput) => apiPost<AcademicYear>(`${endpoints.core.academicYear(yearId)}/terms`, body),
  updateTerm: (termId: string, body: TermInput) => apiPut<AcademicYear>(endpoints.core.term(termId), body),
  activateTerm: (termId: string) => apiPost<AcademicYear>(`${endpoints.core.term(termId)}/activate`),
  closeTerm: (termId: string) => apiPost<AcademicYear>(`${endpoints.core.term(termId)}/close`),

  // structure
  levels: () => apiGet<EducationLevel[]>(endpoints.core.educationLevels),
  addGrade: (levelId: string, body: { name: string; code: string; sequenceNumber: number }) =>
    apiPost<EducationLevel>(`${endpoints.core.educationLevel(levelId)}/grade-levels`, body),
  updateGrade: (gradeId: string, body: { name: string; code: string; sequenceNumber: number }) =>
    apiPut<EducationLevel>(endpoints.core.gradeLevel(gradeId), body),
  streams: () => apiGet<Stream[]>(endpoints.core.streams),
  createStream: (body: { name: string; code?: string }) => apiPost<Stream>(endpoints.core.streams, body),
  updateStream: (id: string, body: { name: string; code?: string }) => apiPut<Stream>(endpoints.core.stream(id), body),
  deleteStream: (id: string) => apiDelete(endpoints.core.stream(id)),
  classes: (academicYearId?: string) =>
    apiGet<SchoolClass[]>(endpoints.core.classes, { params: { academicYearId } }),
  createClass: (body: { academicYearId: string; gradeLevelId: string; streamId?: string; name?: string; capacity?: number }) =>
    apiPost<SchoolClass>(endpoints.core.classes, body),
  generateClasses: (body: { academicYearId: string; gradeLevelIds?: string[]; streamIds?: string[] }) =>
    apiPost<SchoolClass[]>(`${endpoints.core.classes}/generate`, body),
  updateClass: (id: string, body: { name: string; capacity?: number; classTeacherId?: string; active: boolean }) =>
    apiPut<SchoolClass>(endpoints.core.schoolClass(id), body),
  classrooms: () => apiGet<Classroom[]>(endpoints.core.classrooms),
  createClassroom: (body: { name: string; code: string; roomType: RoomType; capacity?: number }) =>
    apiPost<Classroom>(endpoints.core.classrooms, body),
  updateClassroom: (id: string, body: { name: string; code: string; roomType: RoomType; capacity?: number }) =>
    apiPut<Classroom>(endpoints.core.classroom(id), body),
  deleteClassroom: (id: string) => apiDelete(endpoints.core.classroom(id)),
}

export const platformApi = {
  schools: (params: { q?: string; page?: number; size?: number }) =>
    apiGetPage<PageResponse<School>>(endpoints.platform.schools, { params }),
  onboard: (body: OnboardSchoolInput) => apiPost<OnboardSchoolResult>(endpoints.platform.schools, body),
  codeAvailable: (code: string) =>
    apiGet<{ available: boolean }>(endpoints.platform.codeAvailability, { params: { code } }),
  suggestedCalendar: (year: number) =>
    apiGet<{ academicYear: AcademicYearInput; terms: TermInput[] }>(endpoints.platform.suggestedCalendar, { params: { year } }),
  suspend: (id: string) => apiPost<School>(`${endpoints.platform.school(id)}/suspend`),
  reactivate: (id: string) => apiPost<School>(`${endpoints.platform.school(id)}/reactivate`),
}
