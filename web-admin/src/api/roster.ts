import { api } from './client'

export interface RosterRow {
  rowNo: number
  serviceNumber: string | null
  fullName: string | null
  birthDate: string | null
  rank: string | null
  position: string | null
  unitCode: string | null
  phone: string | null
  error: string | null
}

export interface RosterPreview {
  importId: number
  fileName: string
  status: string
  totalRows: number
  errorRows: number
  newCount: number
  removedCount: number
  unitChangedCount: number
  rows: RosterRow[]
}

export interface RosterImportSummary {
  id: number
  fileName: string
  status: string
  totalRecords: number
  errorCount: number
  newCount: number
  removedCount: number
  changedUnitCount: number
  importedAt: string | null
}

export const rosterApi = {
  upload: (file: File) => {
    const fd = new FormData()
    fd.append('file', file)
    return api
      .post<RosterPreview>('/api/cb2/roster/imports', fd, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
      .then((r) => r.data)
  },

  confirm: (importId: number) =>
    api.post<RosterPreview>(`/api/cb2/roster/imports/${importId}/confirm`).then((r) => r.data),

  detail: (importId: number) =>
    api.get<RosterPreview>(`/api/cb2/roster/imports/${importId}`).then((r) => r.data),

  list: () => api.get<RosterImportSummary[]>('/api/cb2/roster/imports').then((r) => r.data),
}