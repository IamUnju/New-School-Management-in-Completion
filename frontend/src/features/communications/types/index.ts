export type DeliveryStatus = 'QUEUED' | 'SENT' | 'DELIVERED' | 'FAILED'

export interface Notification {
  id: string
  type: string
  channel: string
  languageCode: string
  title?: string
  message: string
  createdAt: string
  recipients: { id: string; name?: string; phone?: string; status: DeliveryStatus; attempts: number; nextAttemptAt: string; sentAt?: string; lastError?: string }[]
}

export interface MessageTemplate {
  id: string
  name: string
  channel: string
  languageCode: string
  subject?: string
  body: string
  custom: boolean
}

export interface BulkAudience {
  type: 'ALL' | 'PARENTS' | 'STAFF' | 'STUDENTS' | 'CLASS' | 'GRADE_LEVEL'
  classId?: string
  gradeLevelId?: string
}

export interface Preference {
  type: string
  enabled: boolean
}
