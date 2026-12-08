import { api } from './client'

export interface ViolationItem {
  eventId: number
  eventCode: string
  eventType: string
  severity: string
  domain: string | null
  occurredAt: string
  soldierId: number | null
  soldierName: string | null
  serviceNumber: string | null
  unitId: number | null
  unitName: string | null
  deviceId: number | null
  deviceModel: string | null
  alertId: number | null
  alertStatus: string | null
}

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface ViolationSearchParams {
  page?: number
  size?: number
  unitId?: number
  severity?: string
  eventType?: string
  alertStatus?: string
  keyword?: string
  from?: string
  to?: string
  soldierId?: number
}

export const violationApi = {
  search: (params: ViolationSearchParams) =>
    api
      .get<PageResponse<ViolationItem>>('/api/cb1/violations', { params })
      .then((r) => r.data),
}