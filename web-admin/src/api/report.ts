import { api } from './client'
export const reportApi = {
  weekend: (unitId?: number) => api.get('/api/cb2/reports/weekend', { params: unitId ? { unitId } : {} }).then(r => r.data),
  quarter: (year: number, quarter: number, unitId?: number) => api.get('/api/cb2/reports/quarter', { params: { year, quarter, ...(unitId ? { unitId } : {}) } }).then(r => r.data),
  exportQuarter: async (year: number, quarter: number, format: 'xlsx' | 'pdf', unitId?: number) => {
    const res = await api.get('/api/cb2/reports/quarter/export', { params: { year, quarter, format, ...(unitId ? { unitId } : {}) }, responseType: 'blob' })
    const url = URL.createObjectURL(res.data)
    const a = document.createElement('a')
    a.href = url
    a.download = `bao_cao_quy_${quarter}_${year}.${format}`
    a.click()
    URL.revokeObjectURL(url)
  },
}