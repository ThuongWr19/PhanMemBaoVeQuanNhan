import { api } from './client'

export interface AlertItem {
  id: number
  eventType: string
  severity: string
  domain: string | null
  soldierName: string
  serviceNumber: string
  unitName: string
  deviceModel: string
  occurredAt: string
  status: string
}

export const alertApi = {
  list: (status?: string) =>
    api.get<AlertItem[]>('/api/cb1/alerts', { params: { status } }).then(r => r.data),
  
  ack: (id: number, note: string) =>
    api.post(`/api/cb1/alerts/${id}/ack`, { note }).then(r => r.data),

  confiscate: (id: number, handlingForm: string, note: string) =>
    api.post(`/api/cb1/alerts/${id}/confiscate`, {
      confiscatedAt: new Date().toISOString(),
      handlingForm,
      note
    }).then(r => r.data),
}