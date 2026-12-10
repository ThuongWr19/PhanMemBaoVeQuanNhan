import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { alertApi, type AlertItem } from '../api/alert'
import { useAuthStore } from '../store/authStore'
import { useAlertWebSocket, type WsPayload } from '../hooks/useAlertWebSocket'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Input from '../components/ui/Input'
import Modal from '../components/ui/Modal'
import Spinner from '../components/ui/Spinner'
import { SEVERITY_LABELS, EVENT_TYPE_LABELS, ALERT_STATUS_LABELS, label, formatDateTime } from '../lib/labels'

const STATUS_TABS = [
  { value: 'NEW', label: 'Mới' },
  { value: 'ESCALATED', label: 'Chuyển cấp' },
  { value: 'ACKED', label: 'Đã nhận' },
  { value: 'CONFISCATED', label: 'Đã thu máy' },
]

function severityColor(s: string) {
  return s === 'RED' ? 'red' as const : 'amber' as const
}

export default function AlertDashboard() {
  const nav = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const status = searchParams.get('status') || 'NEW'

  const { jwt } = useAuthStore()

  // ===== Derived Fetch State =====
  const params = useMemo(() => ({ status }), [status])
  const [fetchState, setFetchState] = useState<{ params: typeof params; items: AlertItem[] } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const loading = !fetchState || fetchState.params !== params
  const items = loading ? [] : fetchState.items

  const [connected, setConnected] = useState(false)
  const [selected, setSelected] = useState<AlertItem | null>(null)
  const [actionType, setActionType] = useState<'ACK' | 'CONFISCATE' | null>(null)
  const [note, setNote] = useState('')
  const [handlingForm, setHandlingForm] = useState('')
  const statusRef = useRef(status)

  useEffect(() => { statusRef.current = status }, [status])

  const updateStatus = useCallback((v: string) => {
    const p = new URLSearchParams(searchParams)
    p.set('status', v)
    setSearchParams(p, { replace: true })
  }, [searchParams, setSearchParams])

  const load = useCallback(() => {
    let ignore = false
    alertApi.list(params.status)
      .then((data) => {
        if (!ignore) { setFetchState({ params, items: data }); setError(null) }
      })
      .catch((err) => {
        if (!ignore) {
          const e = err as { response?: { data?: { message?: string } } }
          setError(e.response?.data?.message || 'Lỗi tải dữ liệu')
        }
      })
    return () => { ignore = true }
  }, [params])

  useEffect(() => { return load() }, [load])

  const handleWsMessage = useCallback((payload: WsPayload) => {
    if (payload.type === 'NEW_ALERT' && statusRef.current === 'NEW') load()
    else if (payload.type === 'ESCALATED_TO_CB2') { updateStatus('ESCALATED') }
    else if (payload.type === 'ACKED' || payload.type === 'CONFISCATED') load()
  }, [load, updateStatus])

  useAlertWebSocket({ token: jwt, onMessage: handleWsMessage, onStatusChange: setConnected })

  const handleAction = async () => {
    if (!selected || !actionType) return
    try {
      if (actionType === 'ACK') await alertApi.ack(selected.id, note)
      else await alertApi.confiscate(selected.id, handlingForm, note)
      setSelected(null); setNote(''); setHandlingForm(''); setActionType(null)
      load()
    } catch (err: unknown) {
      const e = err as { response?: { data?: { message?: string } } }
      alert(e.response?.data?.message || 'Lỗi xử lý')
    }
  }

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <div>
            <h1 className="text-xl font-semibold">Cảnh báo vi phạm</h1>
            <p className="text-olive-100 text-sm mt-1">Nhấn vào một dòng để xem chi tiết cảnh báo và xử lý.</p>
          </div>
          <div className="flex items-center gap-2 text-sm text-olive-100">
            <span className={`inline-block w-2 h-2 rounded-full ${connected ? 'bg-olive-100' : 'bg-red-600'}`} />
            {connected ? 'Trực tuyến' : 'Mất kết nối'}
          </div>
        </div>
      </div>

      <div className="flex flex-wrap gap-2">
        {STATUS_TABS.map((s) => (
          <button
            key={s.value}
            onClick={() => updateStatus(s.value)}
            className={`px-3 py-1.5 text-sm rounded-lg border transition-colors ${
              status === s.value
                ? 'bg-olive-700 text-white border-olive-700'
                : 'bg-white text-text-primary border-border-subtle hover:bg-olive-50'
            }`}
          >
            {s.label}
          </button>
        ))}
      </div>

      {error && <div className="p-3 bg-red-50 text-red-700 text-sm rounded-lg">{error}</div>}

      <Card className="overflow-hidden">
        {loading ? (
          <div className="p-10 flex justify-center"><Spinner size="lg" /></div>
        ) : items.length === 0 ? (
          <div className="p-10 text-center text-text-secondary">Không có cảnh báo nào</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700 border-b border-olive-100">
                <tr>
                  <th className="text-left px-4 py-3 font-medium">Mã</th>
                  <th className="text-left px-4 py-3 font-medium">Mức độ</th>
                  <th className="text-left px-4 py-3 font-medium">Hành vi</th>
                  <th className="text-left px-4 py-3 font-medium">Quân nhân</th>
                  <th className="text-left px-4 py-3 font-medium">Đơn vị</th>
                  <th className="text-left px-4 py-3 font-medium">Thời gian</th>
                  <th className="text-left px-4 py-3 font-medium">Trạng thái</th>
                  <th className="text-right px-4 py-3 font-medium">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {items.map((a) => (
                  <tr
                    key={a.id}
                    className="hover:bg-olive-50/50 cursor-pointer transition-colors"
                    onClick={() => nav(`/violations/${a.id}`)}
                  >
                    <td className="px-4 py-3 text-text-secondary">#{a.id}</td>
                    <td className="px-4 py-3"><Badge color={severityColor(a.severity)}>{label(SEVERITY_LABELS, a.severity)}</Badge></td>
                    <td className="px-4 py-3 font-medium">{label(EVENT_TYPE_LABELS, a.eventType)}</td>
                    <td className="px-4 py-3">
                      <div className="font-medium">{a.soldierName}</div>
                      <div className="text-xs text-text-secondary">{a.serviceNumber}</div>
                    </td>
                    <td className="px-4 py-3 text-text-secondary">{a.unitName || 'Chưa gán đơn vị'}</td>
                    <td className="px-4 py-3 text-text-secondary text-xs">{formatDateTime(a.occurredAt)}</td>
                    <td className="px-4 py-3"><Badge color="blue">{label(ALERT_STATUS_LABELS, a.status)}</Badge></td>
                    <td className="px-4 py-3 text-right" onClick={(e) => e.stopPropagation()}>
                      {(a.status === 'NEW' || a.status === 'ESCALATED') && (
                        <div className="inline-flex gap-2">
                          <Button size="sm" onClick={() => { setSelected(a); setActionType('ACK') }}>Đã nhận</Button>
                          <Button size="sm" variant="danger" onClick={() => { setSelected(a); setActionType('CONFISCATE') }}>Thu máy</Button>
                        </div>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      <Modal
        open={!!selected && !!actionType}
        title={actionType === 'ACK' ? 'Xác nhận đã nhận cảnh báo' : 'Ghi nhận thu máy'}
        onClose={() => setSelected(null)}
        footer={
          <>
            <Button variant="secondary" onClick={() => setSelected(null)}>Hủy</Button>
            <Button variant={actionType === 'CONFISCATE' ? 'danger' : 'primary'} onClick={handleAction}>Xác nhận</Button>
          </>
        }
      >
        <div className="space-y-4">
          <p className="text-sm">Quân nhân: <b>{selected?.soldierName}</b> ({selected?.serviceNumber})</p>
          {actionType === 'CONFISCATE' && (
            <Input label="Hình thức xử lý" value={handlingForm} onChange={(e) => setHandlingForm(e.target.value)} />
          )}
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Ghi chú</label>
            <textarea className="w-full px-3 py-2 text-sm border rounded-lg focus:outline-none focus:ring-2 focus:ring-olive-500" rows={3} value={note} onChange={(e) => setNote(e.target.value)} />
          </div>
        </div>
      </Modal>
    </div>
  )
}