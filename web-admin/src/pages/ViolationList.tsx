import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { violationApi, type ViolationItem } from '../api/violation'
import { alertApi } from '../api/alert'
import { useAuthStore } from '../store/authStore'
import { useAlertWebSocket, type WsPayload } from '../hooks/useAlertWebSocket'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import Pagination from '../components/ui/Pagination'
import {
  SEVERITY_LABELS, EVENT_TYPE_LABELS, ALERT_STATUS_LABELS,
  label, formatDateTime, textOr,
} from '../lib/labels'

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
  { value: 'NAIVE_REPEAT_3', label: 'Vào nhầm 3 lần' },
  { value: 'VPN_OFF', label: 'Tắt VPN' },
  { value: 'ADMIN_OFF', label: 'Tắt quyền quản trị' },
  { value: 'DEVICE_OFF', label: 'Tắt nguồn' },
  { value: 'HEARTBEAT_LOST_15', label: 'Mất liên lạc' },
  { value: 'PROTECT_LATE_60', label: 'Bật bảo vệ trễ' },
]

const ALERT_STATUSES = [
  { value: '', label: 'Tất cả xử lý' },
  { value: 'NEW', label: 'Mới' },
  { value: 'ACKED', label: 'Đã nhận' },
  { value: 'ESCALATED', label: 'Chuyển cấp' },
  { value: 'CONFISCATED', label: 'Đã thu máy' },
  { value: 'RESOLVED', label: 'Đã xử lý' },
  { value: 'NO_ALERT', label: 'Chưa có cảnh báo' },
]

function severityColor(severity: string) {
  if (severity === 'RED') return 'red' as const
  if (severity === 'YELLOW') return 'amber' as const
  return 'olive' as const
}

function alertStatusColor(status: string | null) {
  if (!status) return 'gray' as const
  if (status === 'NEW') return 'red' as const
  if (status === 'ACKED') return 'blue' as const
  if (status === 'ESCALATED') return 'amber' as const
  if (status === 'CONFISCATED') return 'olive' as const
  return 'gray' as const
}

export default function ViolationList() {
  const nav = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const { jwt } = useAuthStore()

  const page = Number(searchParams.get('page') || '0')
  const size = 20
  const severity = searchParams.get('severity') || ''
  const eventType = searchParams.get('eventType') || ''
  const alertStatus = searchParams.get('alertStatus') || ''
  const keyword = searchParams.get('keyword') || ''

  const [connected, setConnected] = useState(false)
  const [quickActionId, setQuickActionId] = useState<number | null>(null)

  const updateParam = useCallback((key: string, value: string) => {
    const params = new URLSearchParams(searchParams)
    if (value) {
      params.set(key, value)
    } else {
      params.delete(key)
    }
    if (key !== 'page') params.set('page', '0')
    setSearchParams(params, { replace: true })
  }, [searchParams, setSearchParams])

  const params = useMemo(() => ({
    page,
    size,
    severity: severity || undefined,
    eventType: eventType || undefined,
    alertStatus: alertStatus || undefined,
    keyword: keyword || undefined,
  }), [page, size, severity, eventType, alertStatus, keyword])

  type FetchResult = { items: ViolationItem[]; totalPages: number; totalElements: number }
  const [fetchState, setFetchState] = useState<{ params: typeof params; result: FetchResult } | null>(null)
  const [error, setError] = useState<string | null>(null)

  const isLoading = !fetchState || fetchState.params !== params
  const items = isLoading ? [] : fetchState.result.items
  const totalPages = isLoading ? 0 : fetchState.result.totalPages
  const totalElements = isLoading ? 0 : fetchState.result.totalElements

  const load = useCallback(() => {
    violationApi.search(params).then((data) => {
      setFetchState({ params, result: { items: data.content, totalPages: data.totalPages, totalElements: data.totalElements } })
      setError(null)
    }).catch((err) => {
      const e = err as { response?: { data?: { message?: string } } }
      setError(e.response?.data?.message || 'Không tải được dữ liệu')
    })
  }, [params])

  useEffect(() => {
    let ignore = false
    violationApi.search(params).then((data) => {
      if (!ignore) {
        setFetchState({ params, result: { items: data.content, totalPages: data.totalPages, totalElements: data.totalElements } })
        setError(null)
      }
    }).catch((err) => {
      if (!ignore) {
        const e = err as { response?: { data?: { message?: string } } }
        setError(e.response?.data?.message || 'Không tải được dữ liệu')
      }
    })
    return () => { ignore = true }
  }, [params])

  const handleWsMessage = (payload: WsPayload) => {
    if (['NEW_ALERT', 'ESCALATED_TO_CB2', 'ACKED', 'CONFISCATED'].includes(payload.type)) {
      load()
    }
  }

  useAlertWebSocket({ token: jwt, onMessage: handleWsMessage, onStatusChange: setConnected })

  const canQuickAction = (v: ViolationItem) =>
    !!v.alertId && (v.alertStatus === 'NEW' || v.alertStatus === 'ESCALATED') && v.severity === 'RED'

  const quickAck = async (alertId: number) => {
    setQuickActionId(alertId)
    try {
      await alertApi.ack(alertId, 'Thao tác nhanh từ danh sách')
      load()
    } catch (e) {
      const er = e as { response?: { data?: { message?: string } } }
      alert(er.response?.data?.message || 'Lỗi xác nhận')
    } finally {
      setQuickActionId(null)
    }
  }

  const quickConfiscate = async (alertId: number) => {
    setQuickActionId(alertId)
    try {
      await alertApi.confiscate(alertId, 'Tịch thu thiết bị', 'Thao tác nhanh từ danh sách')
      load()
    } catch (e) {
      const er = e as { response?: { data?: { message?: string } } }
      alert(er.response?.data?.message || 'Lỗi ghi nhận thu máy')
    } finally {
      setQuickActionId(null)
    }
  }

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <div>
            <h1 className="text-xl font-semibold">Danh sách vi phạm và Cảnh báo</h1>
            <p className="text-olive-100 text-sm mt-1">
              Nhấn vào một dòng để xem toàn bộ thông tin chi tiết.
            </p>
          </div>
          <div className="flex items-center gap-2 text-sm text-olive-100">
            <span className={`inline-block w-2 h-2 rounded-full ${connected ? 'bg-olive-100' : 'bg-red-600'}`} />
            {connected ? 'Trực tuyến' : 'Mất kết nối'}
          </div>
        </div>
      </div>

      <Card className="p-4 bg-white border border-border-subtle">
        <div className="grid grid-cols-1 md:grid-cols-4 gap-3">
          <select
            className="px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white focus:ring-2 focus:ring-olive-500 outline-none"
            value={severity}
            onChange={(e) => updateParam('severity', e.target.value)}
          >
            {SEVERITIES.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
          </select>
          <select
            className="px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white focus:ring-2 focus:ring-olive-500 outline-none"
            value={eventType}
            onChange={(e) => updateParam('eventType', e.target.value)}
          >
            {EVENT_TYPES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
          </select>
          <select
            className="px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white focus:ring-2 focus:ring-olive-500 outline-none"
            value={alertStatus}
            onChange={(e) => updateParam('alertStatus', e.target.value)}
          >
            {ALERT_STATUSES.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
          </select>
          <input
            className="px-3 py-2 text-sm border border-border-subtle rounded-lg focus:ring-2 focus:ring-olive-500 outline-none"
            placeholder="Tìm tên, số hiệu, domain, mã sự kiện..."
            defaultValue={keyword}
            onKeyDown={(e) => {
              if (e.key === 'Enter') updateParam('keyword', (e.target as HTMLInputElement).value)
            }}
          />
        </div>
      </Card>

      {error && (
        <div className="p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">{error}</div>
      )}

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
                  <th className="text-left px-4 py-3 font-medium">Tên miền</th>
                  <th className="text-left px-4 py-3 font-medium">Cảnh báo</th>
                  <th className="text-right px-4 py-3 font-medium">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {items.map((item) => (
                  <tr
                    key={item.eventId}
                    className="hover:bg-olive-50/50 cursor-pointer transition-colors"
                    onClick={() => nav(`/violations/${item.eventId}`)}
                  >
                    <td className="px-4 py-3 text-text-secondary whitespace-nowrap text-xs">
                      {formatDateTime(item.occurredAt)}
                    </td>
                    <td className="px-4 py-3">
                      <Badge color={severityColor(item.severity)}>{label(SEVERITY_LABELS, item.severity)}</Badge>
                    </td>
                    <td className="px-4 py-3 font-medium text-text-primary">
                      {label(EVENT_TYPE_LABELS, item.eventType)}
                    </td>
                    <td className="px-4 py-3">
                      <div className="font-medium text-text-primary">{textOr(item.soldierName, 'Không rõ')}</div>
                      <div className="text-xs text-text-secondary">{textOr(item.serviceNumber, 'Không có số hiệu')}</div>
                    </td>
                    <td className="px-4 py-3 text-text-secondary">{textOr(item.unitName, 'Chưa gán đơn vị')}</td>
                    <td className="px-4 py-3 font-mono text-xs text-text-primary">
                      {textOr(item.domain, 'Không có tên miền')}
                    </td>
                    <td className="px-4 py-3">
                      {item.alertStatus ? (
                        <Badge color={alertStatusColor(item.alertStatus)}>
                          {label(ALERT_STATUS_LABELS, item.alertStatus)}
                        </Badge>
                      ) : (
                        <span className="text-text-secondary text-xs">Chưa có cảnh báo</span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right" onClick={(e) => e.stopPropagation()}>
                      {canQuickAction(item) ? (
                        <div className="inline-flex gap-2">
                          <Button size="sm" loading={quickActionId === item.alertId} onClick={() => quickAck(item.alertId!)}>
                            Đã nhận
                          </Button>
                          <Button size="sm" variant="danger" loading={quickActionId === item.alertId} onClick={() => quickConfiscate(item.alertId!)}>
                            Thu máy
                          </Button>
                        </div>
                      ) : (
                        <span className="text-slate-400 text-xs">Xem chi tiết</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      <Pagination
        page={page}
        totalPages={totalPages}
        totalElements={totalElements}
        onPageChange={(p) => updateParam('page', String(p))}
      />
    </div>
  )
}