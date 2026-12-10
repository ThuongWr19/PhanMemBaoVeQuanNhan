import { api } from './client'
export interface OfficerItem { id: number; username: string; fullName: string; role: string; unitId: number | null; unitName: string | null; status: string; otpEnabled: boolean; mustChangePassword: boolean }
export const officerApi = {
  list: () => api.get<OfficerItem[]>('/api/admin/officers').then(r => r.data),
  create: (b: { username: string; fullName: string; role: string; unitId: number | null; tempPassword: string }) => api.post<OfficerItem>('/api/admin/officers', b).then(r => r.data),
  lock: (id: number) => api.post<OfficerItem>(`/api/admin/officers/${id}/lock`).then(r => r.data),
  unlock: (id: number) => api.post<OfficerItem>(`/api/admin/officers/${id}/unlock`).then(r => r.data),
  resetOtp: (id: number) => api.post<OfficerItem>(`/api/admin/officers/${id}/reset-otp`).then(r => r.data),
}