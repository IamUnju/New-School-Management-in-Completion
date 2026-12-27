import { apiDelete, apiGet, apiGetPage, apiPost, apiPut } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { PageResponse } from '@/core/api/types'
import type { Announcement, Audience, CalendarItem, Holiday, SchoolEvent } from '../types'

const e = endpoints.events

export interface EventInput {
  title: string
  description?: string
  type: string
  start: string
  end?: string
  allDay: boolean
  location?: string
  notifyParents: boolean
  audiences: Audience[]
}

export interface AnnouncementInput {
  title: string
  content: string
  expiresAt?: string
  sendSms: boolean
  audiences: Audience[]
}

export const eventsApi = {
  calendar: (from: string, to: string) => apiGet<CalendarItem[]>(e.calendar, { params: { from, to } }),
  list: (from: string, to: string) => apiGet<SchoolEvent[]>(e.root, { params: { from, to } }),
  get: (id: string) => apiGet<SchoolEvent>(`${e.root}/${id}`),
  create: (body: EventInput) => apiPost<SchoolEvent>(e.root, body),
  update: (id: string, body: EventInput) => apiPut<SchoolEvent>(`${e.root}/${id}`, body),
  cancel: (id: string) => apiPost<SchoolEvent>(`${e.root}/${id}/cancel`),
  announcements: (page: number, size: number) => apiGetPage<PageResponse<Announcement>>(e.announcements, { params: { page, size } }),
  createAnnouncement: (body: AnnouncementInput, publish: boolean) =>
    apiPost<Announcement>(e.announcements, body, { params: { publish } }),
  updateAnnouncement: (id: string, body: AnnouncementInput) => apiPut<Announcement>(`${e.announcements}/${id}`, body),
  publishAnnouncement: (id: string) => apiPost<Announcement>(`${e.announcements}/${id}/publish`),
  withdrawAnnouncement: (id: string) => apiPost<Announcement>(`${e.announcements}/${id}/withdraw`),
  deleteAnnouncement: (id: string) => apiDelete(`${e.announcements}/${id}`),
  holidays: () => apiGet<Holiday[]>(e.holidays),
  createHoliday: (body: { name: string; startDate: string; endDate: string }) => apiPost<Holiday>(e.holidays, body),
  updateHoliday: (id: string, body: { name: string; startDate: string; endDate: string }) => apiPut<Holiday>(`${e.holidays}/${id}`, body),
  deleteHoliday: (id: string) => apiDelete(`${e.holidays}/${id}`),
}
