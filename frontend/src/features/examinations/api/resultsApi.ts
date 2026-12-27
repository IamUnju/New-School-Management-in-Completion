import { apiDelete, apiGet, apiPost, apiPut, axiosClient } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type {
  Assessment, AssessmentInput, AssessmentTypeInfo, Broadsheet, CommentType, Computation, DivisionBand, ExaminationSubject,
  GradeBand, GradingSystem, MarkEntry, MarkSheet, PapersResult, ReportCard, ResultsOverview, Sitting, StudentAssignment,
  TeachingSubject,
} from '../types'

const e = endpoints.examinations
const multipart = { headers: { 'Content-Type': 'multipart/form-data' } }

function fileForm(file: File) {
  const form = new FormData()
  form.append('file', file)
  return form
}

async function blob(url: string): Promise<Blob> {
  return (await axiosClient.get<Blob>(url, { responseType: 'blob' })).data
}

/** Saves a downloaded Blob under a file name. */
export function saveBlob(data: Blob, fileName: string) {
  const url = URL.createObjectURL(data)
  const a = document.createElement('a')
  a.href = url
  a.download = fileName
  a.click()
  setTimeout(() => URL.revokeObjectURL(url), 60_000)
}

export interface GradingSystemInput {
  name: string
  bestNSubjects?: number | null
  usesPositions: boolean
  grades: GradeBand[]
  divisions: DivisionBand[]
}

export interface AssessmentTypeInput {
  code: string
  name: string
  defaultWeight?: number | null
  mainExamination: boolean
  levelWeights: { levelId: string; weight?: number | null }[]
}

export interface SittingInput {
  examinationSubjectId: string
  classId: string
  date: string
  startTime: string
  endTime: string
  classroomId?: string
}

export const gradingApi = {
  systems: () => apiGet<GradingSystem[]>(e.gradingSystems),
  updateSystem: (id: string, body: GradingSystemInput) => apiPut<GradingSystem>(e.gradingSystem(id), body),
  types: () => apiGet<AssessmentTypeInfo[]>(e.assessmentTypes),
  createType: (body: AssessmentTypeInput) => apiPost<AssessmentTypeInfo>(e.assessmentTypes, body),
  updateType: (id: string, body: AssessmentTypeInput) => apiPut<AssessmentTypeInfo>(e.assessmentType(id), body),
  defaults: () => apiPost<{ gradingSystemsCreated: number; assessmentTypesCreated: number }>(e.gradingDefaults),
}

export const assessmentsApi = {
  teaching: (termId: string) => apiGet<TeachingSubject[]>(e.teaching, { params: { termId } }),
  list: (params: { termId: string; classId?: string; classSubjectId?: string }) => apiGet<Assessment[]>(e.assessments, { params }),
  create: (body: AssessmentInput) => apiPost<Assessment>(e.assessments, body),
  update: (id: string, body: AssessmentInput) => apiPut<Assessment>(e.assessment(id), body),
  remove: (id: string) => apiDelete(e.assessment(id)),
  publish: (id: string) => apiPost<Assessment>(`${e.assessment(id)}/publish`),
  close: (id: string) => apiPost<Assessment>(`${e.assessment(id)}/close`),
  attach: (id: string, file: File) => apiPost<Assessment>(`${e.assessment(id)}/attachment`, fileForm(file), multipart),
  attachment: (id: string) => blob(`${e.assessment(id)}/attachment`),
  submission: (id: string, studentId: string) => blob(`${e.assessment(id)}/submissions/${studentId}`),
  marks: (id: string) => apiGet<MarkSheet>(`${e.assessment(id)}/marks`),
  saveMarks: (id: string, marks: MarkEntry[]) => apiPut<MarkSheet>(`${e.assessment(id)}/marks`, { marks }),
  submit: (id: string) => apiPost<MarkSheet>(`${e.assessment(id)}/marks/submit`),
  reopen: (id: string) => apiPost<MarkSheet>(`${e.assessment(id)}/marks/reopen`),
}

export const papersApi = {
  subjects: (examId: string) => apiGet<ExaminationSubject[]>(`${e.examination(examId)}/subjects`),
  setSubjects: (examId: string, subjects: { subjectId: string; maximumMarks: number; passMarks?: number | null }[]) =>
    apiPut<ExaminationSubject[]>(`${e.examination(examId)}/subjects`, { subjects }),
  generatePapers: (examId: string) => apiPost<PapersResult>(`${e.examination(examId)}/papers`),
  schedule: (examId: string, classId?: string) => apiGet<Sitting[]>(`${e.examination(examId)}/schedule`, { params: { classId } }),
  addSitting: (examId: string, body: SittingInput) => apiPost<Sitting>(`${e.examination(examId)}/schedule`, body),
  updateSitting: (examId: string, id: string, body: SittingInput) => apiPut<Sitting>(`${e.examination(examId)}/schedule/${id}`, body),
  removeSitting: (examId: string, id: string) => apiDelete(`${e.examination(examId)}/schedule/${id}`),
}

export const resultsApi = {
  overview: (examId: string) => apiGet<ResultsOverview>(`${e.examination(examId)}/results`),
  compute: (examId: string) => apiPost<Computation>(`${e.examination(examId)}/results/compute`),
  broadsheet: (examId: string, classId: string) => apiGet<Broadsheet>(`${e.examination(examId)}/results/classes/${classId}`),
  broadsheetExcel: (examId: string, classId: string) => blob(`${e.examination(examId)}/results/classes/${classId}/broadsheet.xlsx`),
  classPdf: (examId: string, classId: string) => blob(`${e.examination(examId)}/results/classes/${classId}/report-cards.pdf`),
  approve: (examId: string, classId: string) => apiPost<ResultsOverview>(`${e.examination(examId)}/results/classes/${classId}/approve`),
  reject: (examId: string, classId: string, reason: string) =>
    apiPost<ResultsOverview>(`${e.examination(examId)}/results/classes/${classId}/reject`, { reason }),
  publish: (examId: string) => apiPost<ResultsOverview>(`${e.examination(examId)}/results/publish`),
  reportCard: (id: string) => apiGet<ReportCard>(e.reportCard(id)),
  reportCardPdf: (id: string) => blob(`${e.reportCard(id)}/pdf`),
  comment: (id: string, body: { type: CommentType; subjectId?: string; text: string }) =>
    apiPut<ReportCard>(`${e.reportCard(id)}/comments`, body),
  ofStudent: (studentId: string) => apiGet<ReportCard[]>(e.studentReportCards(studentId)),
}

export const myAssignmentsApi = {
  list: () => apiGet<StudentAssignment[]>(e.myAssignments),
  turnIn: (id: string, file: File) => apiPost<StudentAssignment>(`${e.myAssignments}/${id}/submission`, fileForm(file), multipart),
  attachment: (id: string) => blob(`${e.myAssignments}/${id}/attachment`),
  submission: (id: string) => blob(`${e.myAssignments}/${id}/submission`),
}
