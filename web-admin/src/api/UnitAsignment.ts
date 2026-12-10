import { api } from './client'

export interface UnitAssignment {
  id: number
  unitId: number
  officerId: number
  isPrimary: boolean
  note: string
  assignedAt: string | null
  assignedBy: number | null
}

export const unitAssignmentApi = {
  list: () =>
    api.get<UnitAssignment[]>('/api/admin/unit-assignments').then(r => r.data),
  listByUnit: (unitId: number) =>
    api.get<UnitAssignment[]>(`/api/admin/unit-assignments/unit/${unitId}`).then(r => r.data),
  assign: (unitId: number, officerId: number, note?: string) =>
    api.post<UnitAssignment>('/api/admin/unit-assignments', { unitId, officerId, note }).then(r => r.data),
  delete: (id: number) =>
    api.delete(`/api/admin/unit-assignments/${id}`).then(r => r.data),
}