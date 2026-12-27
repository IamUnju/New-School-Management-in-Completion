import { apiDelete, apiGet, apiGetPage, apiPost, apiPut } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { PageResponse } from '@/core/api/types'
import type { Candidate, CandidateFilter, Evaluation, Examination, ExaminationNumber, ExaminationStatus, ExaminationType } from '../types'

const e = endpoints.examinations

export interface ExaminationInput {
  termId: string
  name: string
  type: ExaminationType
  startDate?: string
  endDate?: string
}

export const examinationsApi = {
  list: (academicYearId?: string) => apiGet<Examination[]>(e.list, { params: { academicYearId } }),
  create: (body: ExaminationInput) => apiPost<Examination>(e.list, body),
  update: (id: string, body: ExaminationInput) => apiPut<Examination>(e.examination(id), body),
  remove: (id: string) => apiDelete(e.examination(id)),
  setStatus: (id: string, status: ExaminationStatus) => apiPut<Examination>(`${e.examination(id)}/status`, { status }),
  setRules: (id: string, rules: { gradeLevelId?: string; minimumPercentPaid: number; includeArrears: boolean }[]) =>
    apiPut<Examination>(`${e.examination(id)}/clearance-rules`, { rules }),
  reevaluate: (id: string) => apiPost<Evaluation>(`${e.examination(id)}/re-evaluate`),
  candidates: (id: string, params: { classId?: string; filter: CandidateFilter; q?: string; page: number; size: number }) =>
    apiGetPage<PageResponse<Candidate>>(`${e.examination(id)}/candidates`, { params }),
  override: (id: string, studentId: string, reason: string) => apiPost<ExaminationNumber>(`${e.examination(id)}/numbers/override`, { studentId, reason }),
  reviewQueue: () => apiGet<ExaminationNumber[]>(e.review),
  review: (numberId: string, decision: 'KEEP' | 'CANCEL', reason?: string) => apiPut<ExaminationNumber>(`${e.number(numberId)}/review`, { decision, reason }),
}
