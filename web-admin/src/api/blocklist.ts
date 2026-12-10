import { api } from './client'

export interface Proposal {
  id: number
  domain: string
  category: string
  status: string
  proposedBy: number | null
  proposedNote: string | null
  versionAdded: number | null
  createdAt: string
}

export const blocklistApi = {
  proposals: (status?: string) =>
    api.get<Proposal[]>('/api/admin/blocklist/proposals', { params: { status } }).then(r => r.data),
  proposalDetail: (id: number) =>
    api.get<Proposal>(`/api/admin/blocklist/proposals/${id}`).then(r => r.data),
  approve: (id: number) =>
    api.post<Proposal>(`/api/admin/blocklist/${id}/approve`).then(r => r.data),
  reject: (id: number) =>
    api.post<Proposal>(`/api/admin/blocklist/${id}/reject`).then(r => r.data),
  publicList: () =>
    api.get<{ version: number; domains: { domain: string; category: string }[] }>('/api/public/blocklist').then(r => r.data),
  propose: (domain: string, category: string, note: string) =>
    api.post<Proposal>('/api/cb1/blocklist/propose', { domain, category, note }).then(r => r.data),
}