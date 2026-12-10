import { api } from './client'

export interface ViolationItem {
  // EVENT
  eventId: number
  eventCode: string
  eventType: string
  severity: string
  domain: string | null
  category: string | null
  detailJson: string | null
  occurredAt: string
  receivedAt: string | null

  // SOLDIER
  soldierId: number | null
  soldierName: string | null
  serviceNumber: string | null
  soldierRank: string | null
  soldierPosition: string | null
  soldierPhone: string | null

  // UNIT
  unitId: number | null
  unitName: string | null
  unitCode: string | null

  // DEVICE
  deviceId: number | null
  deviceBrand: string | null
  deviceModel: string | null
  imei: string | null
  machineCode: string | null

  // ALERT
  alertId: number | null
  alertStatus: string | null
  alertCreatedAt: string | null
  alertAckedAt: string | null
  alertResolvedAt: string | null
  alertAssignedTo: number | null
  alertAssignedToName: string | null
  alertEscalatedTo: number | null
  alertEscalatedToName: string | null
  alertEscalatedAt: string | null

  // ACK / XỬ LÝ
  ackOfficerId: number | null
  ackOfficerName: string | null
  ackedAt: string | null
  confiscatedAt: string | null
  handlingForm: string | null
  handlingNote: string | null
  falsePositive: boolean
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

  detail: (eventId: number) =>
    api
      .get<ViolationItem>(`/api/cb1/violations/${eventId}`)
      .then((r) => r.data),
}