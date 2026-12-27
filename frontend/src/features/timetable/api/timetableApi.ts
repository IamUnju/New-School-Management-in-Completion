import { apiDelete, apiGet, apiPost, apiPut, axiosClient } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { GenerationJob, GridView, Period, TimetableChange, TimetableGrid, TimetableVersion } from '../types'

const tt = endpoints.timetable

export interface PeriodInput {
  levelId?: string
  name: string
  sequenceNumber: number
  startTime: string
  endTime: string
  breakPeriod: boolean
}

export const timetableApi = {
  periods: () => apiGet<Period[]>(tt.periods),
  createPeriod: (body: PeriodInput) => apiPost<Period>(tt.periods, body),
  updatePeriod: (id: string, body: PeriodInput) => apiPut<Period>(tt.period(id), body),
  deletePeriod: (id: string) => apiDelete(tt.period(id)),
  defaultPeriods: () => apiPost<Period[]>(`${tt.periods}/defaults`),

  roomAvailability: (classroomId: string) => apiGet<{ classroomId: string; unavailable: { dayOfWeek: number; periodId: string }[] }>(tt.roomAvailability(classroomId)),
  setRoomAvailability: (classroomId: string, unavailable: { dayOfWeek: number; periodId: string }[]) =>
    apiPut<{ classroomId: string; unavailable: { dayOfWeek: number; periodId: string }[] }>(tt.roomAvailability(classroomId), { unavailable }),

  generate: (body: { academicYearId: string; termId?: string; name: string; timeLimitSeconds?: number }) =>
    apiPost<GenerationJob>(tt.generate, body),
  job: (id: string) => apiGet<GenerationJob>(tt.job(id)),
  stopJob: (id: string) => apiPost<GenerationJob>(`${tt.job(id)}/stop`),

  versions: (academicYearId?: string) => apiGet<TimetableVersion[]>(tt.versions, { params: { academicYearId } }),
  publish: (id: string) => apiPost<TimetableVersion>(`${tt.version(id)}/publish`),
  deleteVersion: (id: string) => apiDelete(tt.version(id)),
  grid: (id: string, view: GridView, targetId: string) => apiGet<TimetableGrid>(`${tt.version(id)}/grid`, { params: { view, targetId } }),
  pdf: async (id: string, view: GridView, targetId: string) =>
    (await axiosClient.get<Blob>(`${tt.version(id)}/pdf`, { params: { view, targetId }, responseType: 'blob' })).data,
  mine: () => apiGet<TimetableGrid>(tt.mine),

  moveEntry: (entryId: string, body: { dayOfWeek: number; periodId: string; classroomId?: string; teacherId?: string }) =>
    apiPut<TimetableGrid>(tt.entry(entryId), body),
  deleteEntry: (entryId: string) => apiDelete(tt.entry(entryId)),

  changes: (date: string) => apiGet<TimetableChange[]>(tt.exceptions, { params: { date } }),
  addChange: (entryId: string, body: { date: string; reason?: string; replacementTeacherId?: string }) =>
    apiPost<TimetableChange>(`${tt.entry(entryId)}/exceptions`, body),
  deleteChange: (id: string) => apiDelete(tt.exception(id)),
}
