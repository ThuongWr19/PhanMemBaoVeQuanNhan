import { api } from './client'

export interface ScheduleWindow {
  id: number
  unitId: number | null
  unitName: string | null
  kind: string
  startAt: string
  endAt: string
  reason: string | null
  active: boolean
  createdByName: string | null
}

export interface CreateExceptionRequest {
  unitId: number | null
  kind: 'EXTRA' | 'SUSPENSION'
  startAt: string
  endAt: string
  reason: string
}

export const scheduleApi = {
  list: (unitId?: number) =>
    api
      .get<ScheduleWindow[]>('/api/cb2/schedules', { params: unitId ? { unitId } : {} })
      .then((r) => r.data),
  createException: (body: CreateExceptionRequest) =>
    api.post<ScheduleWindow>('/api/cb2/schedules/exceptions', body).then((r) => r.data),
  deactivate: (id: number) =>
    api.post<ScheduleWindow>(`/api/cb2/schedules/${id}/deactivate`).then((r) => r.data),
}