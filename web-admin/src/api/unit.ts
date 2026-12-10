import { api } from './client'

export interface UnitItem {
  id: number
  code: string
  name: string
  level: string
  parentId: number | null
}

export const unitsApi = {
  list: () => api.get<UnitItem[]>('/api/public/units').then((r) => r.data),
}