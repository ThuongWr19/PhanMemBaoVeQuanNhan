import { api } from './client'
import type { PageResponse, ViolationItem } from './violation'

export interface SoldierDetail {
  id: number
  fullName: string
  serviceNumber: string
  birthDate: string | null
  rank: string | null
  position: string | null
  unitId: number | null
  unitName: string | null
  phone: string | null
  active: boolean

  device: {
    id: number
    platform: string
    brand: string
    model: string
    androidVersion: string
    androidId: string
    imei: string
    machineCode: string
    appVersion: string
    lastSeenAt: string | null
    active: boolean
  } | null

  registration: {
    id: number
    status: string
    rosterMatch: boolean
    photoUrl: string | null
    createdAt: string
  } | null

  protection: {
    vpnStatus: string | null
    adminStatus: string | null
    lastHeartbeatAt: string | null
    online: boolean
  }

  summary: {
    redCount: number
    yellowCount: number
    recordCount: number
    lastViolationAt: string | null
  }
}

export const soldierApi = {
  detail: (id: number) =>
    api.get<SoldierDetail>(`/api/cb1/soldiers/${id}`).then((r) => r.data),

  violations: (id: number, page = 0, size = 20) =>
    api
      .get<PageResponse<ViolationItem>>(`/api/cb1/soldiers/${id}/violations`, {
        params: { page, size },
      })
      .then((r) => r.data),
}