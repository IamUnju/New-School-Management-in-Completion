export type AudienceType = 'ALL' | 'PARENTS' | 'STAFF' | 'STUDENTS' | 'CLASS' | 'GRADE_LEVEL'

export interface Audience {
  type: AudienceType
  classId?: string
  gradeLevelId?: string
  label?: string
}

export interface SchoolEvent {
  id: string
  title: string
  description?: string
  type: string
  start: string
  end?: string
  allDay: boolean
  location?: string
  notifyParents: boolean
  status: 'SCHEDULED' | 'CANCELLED'
  audiences: Audience[]
  createdByName?: string
  createdAt: string
  participants: { userId: string; name: string; status: 'INVITED' | 'CONFIRMED' | 'DECLINED' | 'ATTENDED' }[]
}

export interface Announcement {
  id: string
  title: string
  content: string
  publishedAt?: string
  expiresAt?: string
  sendSms: boolean
  state: 'DRAFT' | 'ACTIVE' | 'EXPIRED'
  audiences: Audience[]
  createdByName?: string
  createdAt: string
}

export interface Holiday {
  id: string
  name: string
  startDate: string
  endDate: string
}

export interface CalendarItem {
  kind: 'EVENT' | 'HOLIDAY' | 'EXAM'
  id: string
  title: string
  type: string
  start?: string
  end?: string
  startDate: string
  endDate?: string
  allDay: boolean
  location?: string
  status?: string
}

export const EVENT_TYPES = ['MEETING', 'SPORTS', 'TRIP', 'GRADUATION', 'EXAM', 'OPENING', 'CLOSING', 'CULTURAL', 'RELIGIOUS', 'OTHER'] as const
