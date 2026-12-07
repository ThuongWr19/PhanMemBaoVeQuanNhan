import { api } from './client'

export interface DashboardStats {
  totalSoldiers: number
  activeDevices: number
  pendingAlerts: number
  pendingRegistrations: number
}

export const dashboardApi = {
  getStats: () =>
    api.get<DashboardStats>('/api/admin/dashboard/stats').then(r => r.data),
}