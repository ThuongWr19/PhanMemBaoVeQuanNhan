import { api } from './client'

export interface CoverageItem {
  service_number: string
  full_name: string
  unit_name?: string
  status?: string
  last_seen_at?: string
}

export interface CoverageResponse {
  notInstalled: CoverageItem[]
  pendingApproval: CoverageItem[]
  inactiveLastFrame: CoverageItem[]
}

export const coverageApi = {
  get: (unitId?: number) =>
    api.get<CoverageResponse>('/api/cb1/coverage', { params: { unitId } }).then(r => r.data),
}