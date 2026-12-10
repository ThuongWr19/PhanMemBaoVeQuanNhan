import { api } from './client'
import type { ViolationItem } from './violation'

export interface DashboardStats {
  totalSoldiers: number
  activeDevices: number
  pendingAlerts: number
  pendingRegistrations: number
}

export interface DetailedDashboardStats {
  totalSoldiers: number
  totalDevices: number
  activeDevices: number
  protectedDevices: number
  lostContactDevices: number
  pendingRegistrations: number
  newRedAlerts: number
  newYellowAlerts: number
  acknowledgedAlerts: number
  confiscatedAlerts: number
  installRate: number
  topDomains: { domain: string; count: number }[]
  recentViolations: ViolationItem[]
  unitStats: {
    unitId: number
    unitName: string
    soldiers: number
    devices: number
    redAlerts: number
    yellowAlerts: number
  }[]
}

export interface WeekendState {
  active: boolean
  serverTime: string
  startAt: string
  endAt: string
  timezone: string
}

export const dashboardApi = {
  getStats: () =>
    api.get<DashboardStats>('/api/admin/dashboard/stats').then((r) => r.data),
  getDetailedStats: (unitId?: number) =>
    api
      .get<DetailedDashboardStats>('/api/cb1/dashboard/stats', {
        params: unitId ? { unitId } : {},
      })
      .then((r) => r.data),
  weekend: () =>
    api.get<WeekendState>('/api/public/weekend/active').then((r) => r.data),
}