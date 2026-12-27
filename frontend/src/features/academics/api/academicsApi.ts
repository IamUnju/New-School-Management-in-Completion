import { apiDelete, apiGet, apiPost, apiPut, axiosClient } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { ApiResponse } from '@/core/api/types'
import type {
  ActivityCalendar, ActivityType, ClassSubject, Combination, CombinationSubjectType, Curriculum, StudentSubjects, Subject,
  SubjectCategory, TeacherLoad,
} from '../types'

const a = endpoints.academics

export interface SubjectInput {
  code: string
  name: string
  category?: SubjectCategory
  description?: string
  active?: boolean
}

export interface ClassSubjectInput {
  classId?: string
  subjectId?: string
  periodsPerWeek: number
  doublePeriods?: number
  requiresRoomType?: string
  active?: boolean
}

export const academicsApi = {
  setupDefaults: () => apiPost<{ subjectsCreated: number; curriculumSubjectsCreated: number; combinationsCreated: number }>(a.setupDefaults),
  subjects: () => apiGet<Subject[]>(a.subjects),
  createSubject: (body: SubjectInput) => apiPost<Subject>(a.subjects, body),
  updateSubject: (id: string, body: SubjectInput) => apiPut<Subject>(a.subject(id), body),

  curriculums: () => apiGet<Curriculum[]>(a.curriculums),
  putCurriculumSubject: (id: string, body: { gradeLevelId: string; subjectId: string; compulsory: boolean }) =>
    apiPut<Curriculum>(`${a.curriculum(id)}/subjects`, body),
  removeCurriculumSubject: async (id: string, gradeLevelId: string, subjectId: string) =>
    (await axiosClient.delete<ApiResponse<Curriculum>>(`${a.curriculum(id)}/subjects`, { params: { gradeLevelId, subjectId } })).data.data,

  combinations: () => apiGet<Combination[]>(a.combinations),
  createCombination: (body: { code: string; name?: string; levelId: string; subjects: { subjectId: string; type: CombinationSubjectType }[] }) =>
    apiPost<Combination>(a.combinations, body),
  updateCombination: (id: string, body: { code: string; name?: string; levelId: string; subjects: { subjectId: string; type: CombinationSubjectType }[] }) =>
    apiPut<Combination>(a.combination(id), body),
  deleteCombination: (id: string) => apiDelete(a.combination(id)),

  classSubjects: (academicYearId: string, classId?: string) =>
    apiGet<ClassSubject[]>(a.classSubjects, { params: { academicYearId, classId } }),
  createClassSubject: (body: ClassSubjectInput) => apiPost<ClassSubject>(a.classSubjects, body),
  updateClassSubject: (id: string, body: ClassSubjectInput) => apiPut<ClassSubject>(a.classSubject(id), body),
  deleteClassSubject: (id: string) => apiDelete(a.classSubject(id)),
  generateClassSubjects: (academicYearId: string, classIds?: string[]) =>
    apiPost<ClassSubject[]>(`${a.classSubjects}/generate`, { academicYearId, classIds }),

  teachers: (academicYearId: string) => apiGet<TeacherLoad[]>(a.teachers, { params: { academicYearId } }),
  assignTeacher: (body: { classSubjectId: string; employeeId: string; termId?: string }) => apiPost<unknown>(a.assignments, body),
  endAssignment: (id: string) => apiDelete(a.assignment(id)),

  studentSubjects: (enrollmentId: string) => apiGet<StudentSubjects>(`${a.enrollment(enrollmentId)}/subjects`),
  setElectives: (enrollmentId: string, classSubjectIds: string[]) =>
    apiPut<StudentSubjects>(`${a.enrollment(enrollmentId)}/electives`, { classSubjectIds }),
  setCombination: (enrollmentId: string, combinationId: string | null) =>
    apiPut<StudentSubjects>(`${a.enrollment(enrollmentId)}/combination`, { combinationId }),

  calendars: (academicYearId?: string) => apiGet<ActivityCalendar[]>(a.calendars, { params: { academicYearId } }),
  createCalendar: (academicYearId: string, name: string) => apiPost<ActivityCalendar>(a.calendars, { academicYearId, name }),
  publishCalendar: (id: string, publish: boolean) => apiPost<ActivityCalendar>(`${a.calendar(id)}/${publish ? 'publish' : 'unpublish'}`),
  deleteCalendar: (id: string) => apiDelete(a.calendar(id)),
  addCalendarItem: (id: string, body: { termId?: string; title: string; startDate: string; endDate?: string; activityType: ActivityType }) =>
    apiPost<ActivityCalendar>(`${a.calendar(id)}/items`, body),
  removeCalendarItem: async (id: string, itemId: string) =>
    (await axiosClient.delete<ApiResponse<ActivityCalendar>>(`${a.calendar(id)}/items/${itemId}`)).data.data,
}
