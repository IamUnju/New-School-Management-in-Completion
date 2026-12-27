import { apiGet, apiPost, axiosClient } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { ReportCard, StudentAssignment } from '@/features/examinations/types'
import type { TimetableGrid } from '@/features/timetable/types'
import type {
  ChildOverview, PayNowInput, PayNowResult, PortalAnnouncement, PortalCalendarItem, PortalChild, PortalFeesResponse,
} from '../types'

const p = endpoints.portal

async function blob(url: string): Promise<Blob> {
  return (await axiosClient.get<Blob>(url, { responseType: 'blob' })).data
}

/** Parent and student portal API. Every call is checked on the server: own children (or oneself) only. */
export const portalApi = {
  children: () => apiGet<PortalChild[]>(p.children),
  overview: (studentId: string) => apiGet<ChildOverview>(p.overview(studentId)),
  calendar: (studentId: string, from: string, to: string) =>
    apiGet<PortalCalendarItem[]>(p.calendar(studentId), { params: { from, to } }),
  announcements: (studentId: string) => apiGet<PortalAnnouncement[]>(p.announcements(studentId)),
  reportCards: (studentId: string) => apiGet<ReportCard[]>(p.reportCards(studentId)),
  reportCardPdf: (studentId: string, reportCardId: string) => blob(p.reportCardPdf(studentId, reportCardId)),
  assignments: (studentId: string) => apiGet<StudentAssignment[]>(p.assignments(studentId)),
  timetable: (studentId: string) => apiGet<TimetableGrid>(p.timetable(studentId)),
  fees: (studentId: string) => apiGet<PortalFeesResponse>(p.fees(studentId)),
  receipt: (studentId: string, paymentId: string) => blob(p.receipt(studentId, paymentId)),
  payNow: (studentId: string, input: PayNowInput) => apiPost<PayNowResult, PayNowInput>(p.payNow(studentId), input),
}
