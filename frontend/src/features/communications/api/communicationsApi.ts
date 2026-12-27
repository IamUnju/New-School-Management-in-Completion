import { apiDelete, apiGet, apiGetPage, apiPost, apiPut } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { PageResponse } from '@/core/api/types'
import type { BulkAudience, DeliveryStatus, MessageTemplate, Notification, Preference } from '../types'

const c = endpoints.communications

export const communicationsApi = {
  messages: (params: { type?: string; status?: DeliveryStatus; q?: string; page: number; size: number }) =>
    apiGetPage<PageResponse<Notification>>(c.messages, { params: Object.fromEntries(Object.entries(params).filter(([, v]) => v !== undefined && v !== '')) }),
  retry: (recipientId: string) => apiPost<Notification>(`${c.recipient(recipientId)}/retry`),
  templates: () => apiGet<MessageTemplate[]>(c.templates),
  saveTemplate: (body: { name: string; channel: string; languageCode: string; subject?: string; body: string }) => apiPut<MessageTemplate>(c.templates, body),
  resetTemplate: (id: string) => apiDelete(c.template(id)),
  previewAudience: (audiences: BulkAudience[]) => apiPost<{ recipients: number; sample: string[] }>(`${c.bulk}/preview`, audiences),
  sendBulk: (body: { audiences: BulkAudience[]; message: string }) => apiPost<{ messageId: string; recipients: number }>(c.bulk, body),
  preferences: () => apiGet<Preference[]>(c.preferences),
  updatePreferences: (preferences: Preference[]) => apiPut<Preference[]>(c.preferences, { preferences }),
}
