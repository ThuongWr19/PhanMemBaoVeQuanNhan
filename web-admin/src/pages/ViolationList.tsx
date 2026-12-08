import { useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { violationApi, type ViolationItem } from '../api/violation'
import { useAuthStore } from '../store/authStore'
import Badge from '../components/ui/Badge'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import Pagination from '../components/ui/Pagination'

const SEVERITIES = [
  { value: '', label: 'Tất cả mức' },
  { value: 'RED', label: 'Đỏ' },
  { value: 'YELLOW', label: 'Vàng' },
  { value: 'RECORD', label: 'Ghi nhận' },
]

const EVENT_TYPES = [
  { value: '', label: 'Tất cả hành vi' },
  { value: 'DELIBERATE_ACCESS', label: 'Cố tình truy cập' },
  { value: 'BLOCKED_VISIT', label: 'Chặn truy cập' },
  { value: 'NAIVE_REPEAT_3', label: 'Vào nhầm ≥ 3 lần' },
  { value: 'VPN_OFF', label: 'Tắt VPN' },
  { value: 'ADMIN_OFF', label: 'Tắt quyền quản trị' },
  { value: 'DEVICE_OFF', label: 'Tắt nguồn' },
  { value: 'HEARTBEAT_LOST_15', label: 'Mất liên lạc' },
]

const ALERT_STATUSES = [
  { value: '', label: 'Tất cả xử lý' },
  { value: 'NEW', label: 'Mới' },
  { value: 'ACKED', label: 'Đã nhận' },
  { value: 'ESCALATED', label: 'Chuyển cấp' },
  { value: 'CONFISCATED', label: 'Đã thu máy' },
  { value: 'NO_ALERT', label: 'Chưa có alert' },
]

function severityColor(severity: string) {
  if (severity === 'RED') return 'red' as const
  if (severity === 'YELLOW') return 'orange' as const
  return 'gray' as const
}

function eventName(type: string) {
  const found = EVENT_TYPES.find((t) => t.value === type)
  return found ? found.label : type
}

export default function ViolationList() {
  const nav = useNavigate()
  const user = useAuthStore((s) => s.user)

  const [page, setPage] = useState(0)
  const [size] = useState(20)
  const [severity, setSeverity] = useState('')
  const [eventType, setEventType] = useState('')
  const [alertStatus, setAlertStatus] = useState('')
  const [keyword, setKeyword] = useState('')

  const params = useMemo(
    () => ({
      page,
      size,
      severity: severity || undefined,
      eventType: eventType || undefined,
      alertStatus: alertStatus || undefined,
      keyword: keyword || undefined,
    }),
    [page, size, severity, eventType, alertStatus, keyword]
  )

  // Derived Fetch State Pattern
  type FetchResult = { items: ViolationItem[], totalPages: number, totalElements: number }
  const [fetchState, setFetchState] = useState<{ params: typeof params, result: FetchResult } | null>(null)
  const [error, setError] = useState<string | null>(null)

  const isLoading = !fetchState || fetchState.params !== params
  const items = isLoading ? [] : fetchState.result.items
  const totalPages = isLoading ? 0 : fetchState.result.totalPages
  const totalElements = isLoading ? 0 : fetchState.result.totalElements

  useEffect(() => {
    let ignore = false
    
    violationApi.search(params)
      .then((data) => {
        if (!ignore) {
          setFetchState({ 
            params, 
            result: { items: data.content, totalPages: data.totalPages, totalElements: data.totalElements } 
          })
          setError(null)
        }
      })
      .catch((err) => {
        if (!ignore) {
          const e = err as { response?: { data?: { message?: string } } }
          setError(e.response?.data?.message || 'Không tải được dữ liệu')
        }
      })
      
    return () => { ignore = true }
  }, [params])

  const resetPage = () => setPage(0)

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-text-primary mb-1">Danh sách vi phạm</h1>
        <p className="text-sm text-text-secondary">
          {user?.role === 'QT' ? 'Admin có thể xem toàn bộ và lọc theo đơn vị.' : 'Cán bộ chỉ xem được đơn vị phụ trách.'}
        </p>
      </div>

      {/* Filter Card */}
      <Card className="p-4 bg-white border border-border-subtle">
        <div className="grid grid-cols-1 md:grid-cols-4 gap-3">
          <select className="px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white focus:ring-2 focus:ring-olive-500 outline-none" value={severity} onChange={(e) => { setSeverity(e.target.value); resetPage() }}>
            {SEVERITIES.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
          </select>
          <select className="px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white focus:ring-2 focus:ring-olive-500 outline-none" value={eventType} onChange={(e) => { setEventType(e.target.value); resetPage() }}>
            {EVENT_TYPES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
          </select>
          <select className="px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white focus:ring-2 focus:ring-olive-500 outline-none" value={alertStatus} onChange={(e) => { setAlertStatus(e.target.value); resetPage() }}>
            {ALERT_STATUSES.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
          </select>
          <input
            className="px-3 py-2 text-sm border border-border-subtle rounded-lg focus:ring-2 focus:ring-olive-500 outline-none"
            placeholder="Tìm tên, số hiệu, domain..."
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            onKeyDown={(e) => { if (e.key === 'Enter') resetPage() }}
          />
        </div>
      </Card>

      {error && <div className="p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">{error}</div>}

      {/* Data Table */}
      <Card className="overflow-hidden bg-white border border-border-subtle">
        {isLoading ? (
          <div className="p-10 flex justify-center"><Spinner size="lg" /></div>
        ) : items.length === 0 ? (
          <div className="p-10 text-center text-text-secondary">Không có dữ liệu</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700 border-b border-olive-100">
                <tr>
                  <th className="text-left px-4 py-3 font-medium">Thời gian</th>
                  <th className="text-left px-4 py-3 font-medium">Mức</th>
                  <th className="text-left px-4 py-3 font-medium">Hành vi</th>
                  <th className="text-left px-4 py-3 font-medium">Quân nhân</th>
                  <th className="text-left px-4 py-3 font-medium">Đơn vị</th>
                  <th className="text-left px-4 py-3 font-medium">Domain</th>
                  <th className="text-left px-4 py-3 font-medium">Xử lý</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {items.map((item) => (
                  <tr
                    key={item.eventId}
                    className="hover:bg-olive-50/50 cursor-pointer transition-colors"
                    onClick={() => { if (item.soldierId) nav(`/soldiers/${item.soldierId}`) }}
                  >
                    <td className="px-4 py-3 text-text-secondary whitespace-nowrap text-xs">
                      {new Date(item.occurredAt).toLocaleString('vi-VN')}
                    </td>
                    <td className="px-4 py-3"><Badge color={severityColor(item.severity)}>{item.severity}</Badge></td>
                    <td className="px-4 py-3 font-medium text-text-primary">{eventName(item.eventType)}</td>
                    <td className="px-4 py-3">
                      <div className="font-medium text-text-primary">{item.soldierName || '—'}</div>
                      <div className="text-xs text-text-secondary">{item.serviceNumber || ''}</div>
                    </td>
                    <td className="px-4 py-3 text-text-secondary">{item.unitName || '—'}</td>
                    <td className="px-4 py-3 font-mono text-xs text-text-primary">{item.domain || '—'}</td>
                    <td className="px-4 py-3">
                      {item.alertStatus ? <Badge color="blue">{item.alertStatus}</Badge> : <span className="text-text-secondary text-xs">Chưa alert</span>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
    </div>
  )
}