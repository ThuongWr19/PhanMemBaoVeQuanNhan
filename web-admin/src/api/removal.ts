import { api } from './client'

export interface RemovalItem {
  id: number
  soldierId: number
  deviceId: number
  soldierName: string | null
  serviceNumber: string | null
  unitName: string | null
  machineCode: string | null
  deviceModel: string | null
  reason: string
  status: string
  note: string | null
  requestedByName: string | null
  approvedByName: string | null
  rejectedReason: string | null
  createdAt: string | null
  decidedAt: string | null
  appliedAt: string | null
  completedAt: string | null
}

export const REMOVAL_REASONS = [
  { value: 'DISCHARGE', label: 'Xuất ngũ' },
  { value: 'TRANSFER_REGION', label: 'Chuyển quân khu' },
  { value: 'END_TOUR', label: 'Hết đợt công tác' },
  { value: 'CHANGE_DEVICE', label: 'Đổi máy' },
]

export const removalApi = {
  list: (status?: string) =>
    api.get<RemovalItem[]>('/api/cb1/removal-requests', { params: status ? { status } : {} }).then(r => r.data),
  detail: (id: number) =>
    api.get<RemovalItem>(`/api/cb1/removal-requests/${id}`).then(r => r.data),
  create: (machineCode: string, reason: string, note: string) =>
    api.post<RemovalItem>('/api/cb1/removal-requests', { machineCode, reason, note }).then(r => r.data),
  complete: (id: number) =>
    api.post<RemovalItem>(`/api/cb1/removal-requests/${id}/complete`).then(r => r.data),
  approve: (id: number) =>
    api.post<RemovalItem>(`/api/cb2/removal-requests/${id}/approve`).then(r => r.data),
  reject: (id: number, reason: string) =>
    api.post<RemovalItem>(`/api/cb2/removal-requests/${id}/reject`, { reason }).then(r => r.data),
}