import { api } from './client'

export interface RegistrationItem {
  id: number
  soldierName: string
  serviceNumber: string
  unitName: string
  deviceModel: string
  status: string
  rosterMatch: boolean
  createdAt: string
  photoUrl: string | null
}

export const registrationApi = {
  list: (status?: string) =>
    api.get<RegistrationItem[]>('/api/cb1/registrations', { params: { status } }).then(r => r.data),
  detail: (id: number) =>
    api.get<RegistrationItem>(`/api/cb1/registrations/${id}`).then(r => r.data),
  approve: (id: number) =>
    api.post<RegistrationItem>(`/api/cb1/registrations/${id}/approve`).then(r => r.data),
  reject: (id: number, reason: string) =>
    api.post<RegistrationItem>(`/api/cb1/registrations/${id}/reject`, { reason }).then(r => r.data),
}